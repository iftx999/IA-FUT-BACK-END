package br.com.gestaofutebol.alertas.aplicacao;

import br.com.gestaofutebol.alertas.dominio.Destinatario;
import br.com.gestaofutebol.alertas.dominio.Fato;
import br.com.gestaofutebol.alertas.dominio.MotorDeAlertas;
import br.com.gestaofutebol.alertas.dominio.Notificacao;
import br.com.gestaofutebol.alertas.dominio.Notificacoes;
import br.com.gestaofutebol.alertas.dominio.PreferenciasDeNotificacao;
import br.com.gestaofutebol.alertas.dominio.PreferenciasDoUsuario;
import br.com.gestaofutebol.alertas.dominio.RegraAlerta;
import br.com.gestaofutebol.alertas.dominio.RegrasDeAlerta;
import br.com.gestaofutebol.alertas.dominio.whatsapp.CanalWhatsapp;
import br.com.gestaofutebol.alertas.dominio.whatsapp.Consentimentos;
import br.com.gestaofutebol.alertas.dominio.whatsapp.Envio;
import br.com.gestaofutebol.alertas.dominio.whatsapp.Envios;
import br.com.gestaofutebol.alertas.dominio.whatsapp.ModeloDeMensagem;
import br.com.gestaofutebol.compartilhado.aplicacao.Calendario;
import br.com.gestaofutebol.compartilhado.aplicacao.CanalEmail;
import br.com.gestaofutebol.compartilhado.aplicacao.PublicadorDeEventos;
import br.com.gestaofutebol.identidade.dominio.Usuarios;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ponto de entrada do motor de alertas: recebe um {@link Fato} e grava as notificações na mesma
 * transação de quem o produziu (o alerta existe se e só se o fato existe). Os e-mails e o WhatsApp
 * saem depois do commit, pelo {@link DespachoDeEmails} e pelo {@link DespachoDeWhatsapp}. Fase 2: o mesmo método passa a ser chamado pelo
 * consumidor da fila (ADR 0007).
 */
@Service
public class AlertaServico {

    private final RegrasDeAlerta regras;
    private final Notificacoes notificacoes;
    private final PreferenciasDeNotificacao preferencias;
    private final Usuarios usuarios;
    private final CanalEmail email;
    private final CanalWhatsapp whatsapp;
    private final Consentimentos consentimentos;
    private final Envios envios;
    private final PublicadorDeEventos eventos;
    private final Clock relogio;
    private final MotorDeAlertas motor = new MotorDeAlertas(Calendario.FUSO);

    public AlertaServico(
            RegrasDeAlerta regras,
            Notificacoes notificacoes,
            PreferenciasDeNotificacao preferencias,
            Usuarios usuarios,
            CanalEmail email,
            CanalWhatsapp whatsapp,
            Consentimentos consentimentos,
            Envios envios,
            PublicadorDeEventos eventos,
            Clock relogio) {
        this.regras = regras;
        this.notificacoes = notificacoes;
        this.preferencias = preferencias;
        this.usuarios = usuarios;
        this.email = email;
        this.whatsapp = whatsapp;
        this.consentimentos = consentimentos;
        this.envios = envios;
        this.eventos = eventos;
        this.relogio = relogio;
    }

    @Transactional
    public List<Notificacao> registrar(Fato fato) {
        RegraAlerta regra = regras.vigente(fato.clubeId(), fato.tipo());
        if (!regra.ativa()) {
            return List.of();
        }
        List<Destinatario> candidatos = usuarios.ativosComPerfis(fato.clubeId(), regra.destinatarios()).stream()
                .map(u -> new Destinatario(u.id(), u.perfil()))
                .toList();
        if (candidatos.isEmpty()) {
            return List.of();
        }
        Instant agora = Instant.now(relogio);
        List<UUID> ids = candidatos.stream().map(Destinatario::usuarioId).toList();
        Map<UUID, PreferenciasDoUsuario> escolhas = preferencias.dosUsuarios(fato.clubeId(), ids);
        Optional<ModeloDeMensagem> modelo = ModeloDeMensagem.de(fato.tipo()).filter(m -> whatsapp.disponivel());
        Set<UUID> comWhatsapp = modelo.isPresent() ? consentimentos.comAtivo(fato.clubeId(), ids) : Set.of();
        List<Notificacao> geradas = motor.gerar(
                fato,
                regra,
                candidatos,
                escolhas,
                notificacoes.notificadosPor(fato.clubeId(), fato.chave()),
                email.disponivel(),
                comWhatsapp,
                agora);
        notificacoes.salvarTodas(geradas);
        boolean emailAgora = geradas.stream()
                .map(Notificacao::emailEnviarEm)
                .filter(Objects::nonNull)
                .anyMatch(quando -> !quando.isAfter(agora));
        if (emailAgora) {
            eventos.publicar(new EmailsAgendados(fato.clubeId()));
        }
        modelo.ifPresent(m -> agendarWhatsapp(m, regra, geradas, escolhas, comWhatsapp, agora));
        return geradas;
    }

    private void agendarWhatsapp(
            ModeloDeMensagem modelo,
            RegraAlerta regra,
            List<Notificacao> geradas,
            Map<UUID, PreferenciasDoUsuario> escolhas,
            Set<UUID> comWhatsapp,
            Instant agora) {
        boolean jaSai = false;
        for (Notificacao n : geradas) {
            PreferenciasDoUsuario escolha = escolhas.get(n.usuarioId());
            if (!comWhatsapp.contains(n.usuarioId())
                    || !escolha.canais(n.tipo()).whatsapp()) {
                continue;
            }
            Instant quando = motor.quandoEnviar(regra.prioridade(), escolha, agora);
            envios.criar(Envio.pendente(n.clubeId(), n.usuarioId(), n.id(), modelo.nome(), quando, agora));
            jaSai |= !quando.isAfter(agora);
        }
        if (jaSai) {
            eventos.publicar(new MensagensAgendadas(regra.clubeId()));
        }
    }
}
