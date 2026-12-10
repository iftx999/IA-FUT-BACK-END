package br.com.gestaofutebol.alertas.aplicacao;

import br.com.gestaofutebol.alertas.dominio.Fato;
import br.com.gestaofutebol.alertas.dominio.Notificacao;
import br.com.gestaofutebol.alertas.dominio.Notificacoes;
import br.com.gestaofutebol.alertas.dominio.PreferenciasDeNotificacao;
import br.com.gestaofutebol.alertas.dominio.whatsapp.CanalWhatsapp;
import br.com.gestaofutebol.alertas.dominio.whatsapp.Consentimento;
import br.com.gestaofutebol.alertas.dominio.whatsapp.Consentimentos;
import br.com.gestaofutebol.alertas.dominio.whatsapp.Envio;
import br.com.gestaofutebol.alertas.dominio.whatsapp.Envios;
import br.com.gestaofutebol.alertas.dominio.whatsapp.FalhaNoWhatsappException;
import br.com.gestaofutebol.alertas.dominio.whatsapp.ModeloDeMensagem;
import br.com.gestaofutebol.alertas.dominio.whatsapp.SituacaoDoEnvio;
import br.com.gestaofutebol.compartilhado.aplicacao.Calendario;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.identidade.dominio.Usuarios;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Manda as mensagens vencidas, uma transação por mensagem: quem sai do canal espera no máximo a que está
 * em curso, e nenhuma outra sai depois. Antes de cada uma confere de novo consentimento, escolha e
 * limite do dia. Falha fica registrada no envio e nunca chega ao motor de alertas; o alerta que não saiu
 * aparece no painel. Número e texto nunca vão para log.
 */
@Service
@EnableConfigurationProperties(PropriedadesDoCanalWhatsapp.class)
public class DespachoDeWhatsapp {

    private static final Logger LOG = LoggerFactory.getLogger(DespachoDeWhatsapp.class);

    static final String SEM_CONSENTIMENTO = "SEM_CONSENTIMENTO";
    static final String TIPO_DESLIGADO = "TIPO_DESLIGADO";
    static final String LIMITE_DIARIO = "LIMITE_DIARIO";

    private final Envios envios;
    private final Consentimentos consentimentos;
    private final Notificacoes notificacoes;
    private final PreferenciasDeNotificacao preferencias;
    private final Usuarios usuarios;
    private final CanalWhatsapp canal;
    private final AlertaServico alertas;
    private final ContextoDeClube contexto;
    private final TransactionTemplate transacao;
    private final PropriedadesDoCanalWhatsapp propriedades;
    private final Clock relogio;

    public DespachoDeWhatsapp(
            Envios envios,
            Consentimentos consentimentos,
            Notificacoes notificacoes,
            PreferenciasDeNotificacao preferencias,
            Usuarios usuarios,
            CanalWhatsapp canal,
            AlertaServico alertas,
            ContextoDeClube contexto,
            PlatformTransactionManager transacoes,
            PropriedadesDoCanalWhatsapp propriedades,
            Clock relogio) {
        this.envios = envios;
        this.consentimentos = consentimentos;
        this.notificacoes = notificacoes;
        this.preferencias = preferencias;
        this.usuarios = usuarios;
        this.canal = canal;
        this.alertas = alertas;
        this.contexto = contexto;
        this.transacao = new TransactionTemplate(transacoes);
        this.transacao.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.propriedades = propriedades;
        this.relogio = relogio;
    }

    @Async
    @TransactionalEventListener
    public void aposCommit(MensagensAgendadas evento) {
        enviarDevidas(evento.clubeId());
    }

    /** Pega as adiadas pelo horário silencioso e as que falharam antes. */
    @Scheduled(
            fixedDelayString = "${gf.alertas.whatsapp.intervalo}",
            initialDelayString = "${gf.alertas.whatsapp.intervalo}")
    void enviarVencidas() {
        if (canal.disponivel()) {
            for (UUID clube : envios.clubesComDevidos(Instant.now(relogio))) {
                try {
                    enviarDevidas(clube);
                } catch (RuntimeException e) {
                    // O problema de um clube não segura os outros.
                    LOG.error("Despacho do WhatsApp parou: clube={}", clube, e);
                }
            }
        }
    }

    public void enviarDevidas(UUID clubeId) {
        if (!canal.disponivel()) {
            return;
        }
        // O que entrar na fila durante a passada fica para o próprio despacho ou para a passada seguinte.
        Instant agora = Instant.now(relogio);
        Boolean continuar;
        do {
            continuar = contexto.executarComo(clubeId, () -> transacao.execute(status -> enviarUma(clubeId, agora)));
        } while (Boolean.TRUE.equals(continuar));
    }

    private boolean enviarUma(UUID clubeId, Instant ate) {
        Optional<Envio> proximo = envios.proximoDevido(clubeId, ate);
        if (proximo.isEmpty()) {
            return false;
        }
        Envio envio = proximo.get();
        Instant agora = Instant.now(relogio);
        Notificacao alerta = notificacoes.porId(clubeId, envio.notificacaoId()).orElseThrow();
        Optional<Consentimento> consentimento = consentimentos.ativoParaEnvio(clubeId, envio.usuarioId());
        boolean usuarioAtivo =
                usuarios.porId(clubeId, envio.usuarioId()).map(Usuario::ativo).orElse(false);
        if (consentimento.isEmpty() || !usuarioAtivo) {
            naoSaiu(envio.semEnviar(SituacaoDoEnvio.CANCELADO, SEM_CONSENTIMENTO, agora));
            return true;
        }
        if (!preferencias
                .doUsuario(clubeId, envio.usuarioId())
                .canais(alerta.tipo())
                .whatsapp()) {
            naoSaiu(envio.semEnviar(SituacaoDoEnvio.CANCELADO, TIPO_DESLIGADO, agora));
            return true;
        }
        LocalDate hoje = LocalDate.ofInstant(agora, Calendario.FUSO);
        int limite = propriedades.limiteDiario();
        OptionalInt usadas = envios.reservar(clubeId, hoje, limite);
        if (usadas.isEmpty()) {
            naoSaiu(envio.semEnviar(SituacaoDoEnvio.BLOQUEADO, LIMITE_DIARIO, agora));
            alertas.registrar(new Fato.LimiteDoWhatsapp(clubeId, hoje, true, limite, limite));
            return true;
        }
        try {
            String id = canal.enviar(new CanalWhatsapp.Mensagem(
                    consentimento.get().telefone(),
                    envio.modelo(),
                    ModeloDeMensagem.de(alerta.tipo()).orElseThrow().parametros(alerta),
                    ModeloDeMensagem.botao(alerta)));
            envios.atualizar(envio.enviado(id, agora));
        } catch (FalhaNoWhatsappException e) {
            envios.devolver(clubeId, hoje);
            falhou(envio, e, agora);
            return true;
        }
        if (usadas.getAsInt() >= propriedades.avisarEm() && usadas.getAsInt() < limite) {
            alertas.registrar(new Fato.LimiteDoWhatsapp(clubeId, hoje, false, usadas.getAsInt(), limite));
        }
        return true;
    }

    private void falhou(Envio envio, FalhaNoWhatsappException e, Instant agora) {
        int tentativas = envio.tentativas() + 1;
        boolean desistir = e.definitiva() || tentativas >= propriedades.maximoTentativas();
        LOG.warn(
                "Falha ao enviar WhatsApp: envio={} usuario={} codigo={} tentativa={} desistiu={}",
                envio.id(),
                envio.usuarioId(),
                e.codigo(),
                tentativas,
                desistir);
        if (desistir) {
            naoSaiu(envio.falhou(e.codigo(), agora));
        } else {
            envios.atualizar(envio.tentarDeNovo(
                    agora.plus(propriedades.novaTentativa().multipliedBy(tentativas)), e.codigo(), agora));
        }
    }

    private void naoSaiu(Envio envio) {
        envios.atualizar(envio);
        notificacoes.mostrarNoPainel(envio.clubeId(), envio.notificacaoId());
    }
}
