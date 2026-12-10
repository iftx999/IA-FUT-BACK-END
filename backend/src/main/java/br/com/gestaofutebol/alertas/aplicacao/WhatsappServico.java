package br.com.gestaofutebol.alertas.aplicacao;

import br.com.gestaofutebol.alertas.dominio.whatsapp.CanalWhatsapp;
import br.com.gestaofutebol.alertas.dominio.whatsapp.Consentimento;
import br.com.gestaofutebol.alertas.dominio.whatsapp.Consentimento.Encerramento;
import br.com.gestaofutebol.alertas.dominio.whatsapp.Consentimentos;
import br.com.gestaofutebol.alertas.dominio.whatsapp.Envio;
import br.com.gestaofutebol.alertas.dominio.whatsapp.Envios;
import br.com.gestaofutebol.alertas.dominio.whatsapp.FalhaNoWhatsappException;
import br.com.gestaofutebol.alertas.dominio.whatsapp.ModeloDeMensagem;
import br.com.gestaofutebol.alertas.dominio.whatsapp.ResumoDeCodigo;
import br.com.gestaofutebol.alertas.dominio.whatsapp.SituacaoDoEnvio;
import br.com.gestaofutebol.alertas.dominio.whatsapp.Telefone;
import br.com.gestaofutebol.alertas.dominio.whatsapp.TermoDeConsentimento;
import br.com.gestaofutebol.compartilhado.aplicacao.Calendario;
import br.com.gestaofutebol.compartilhado.aplicacao.ConflitoException;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.ServicoExternoException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Entrada e saída do próprio usuário no canal WhatsApp (T031) e o uso do dia, para o gestor. */
@Service
public class WhatsappServico {

    private static final Logger LOG = LoggerFactory.getLogger(WhatsappServico.class);

    public record Situacao(boolean disponivel, Optional<Consentimento> ativo, Optional<Consentimento> pendente) {}

    public record Uso(
            boolean disponivel, LocalDate dia, int usadas, int limite, Map<SituacaoDoEnvio, Integer> porSituacao) {}

    private final Consentimentos consentimentos;
    private final Envios envios;
    private final CanalWhatsapp canal;
    private final ResumoDeCodigo resumo;
    private final ContextoDeClube contexto;
    private final PropriedadesDoCanalWhatsapp propriedades;
    private final Clock relogio;
    private final SecureRandom sorteio = new SecureRandom();

    public WhatsappServico(
            Consentimentos consentimentos,
            Envios envios,
            CanalWhatsapp canal,
            ResumoDeCodigo resumo,
            ContextoDeClube contexto,
            PropriedadesDoCanalWhatsapp propriedades,
            Clock relogio) {
        this.consentimentos = consentimentos;
        this.envios = envios;
        this.canal = canal;
        this.resumo = resumo;
        this.contexto = contexto;
        this.propriedades = propriedades;
        this.relogio = relogio;
    }

    @Transactional
    public Situacao situacao(UUID usuarioId) {
        if (!canal.disponivel()) {
            return new Situacao(false, Optional.empty(), Optional.empty());
        }
        UUID clubeId = contexto.clubeAtual();
        Instant agora = Instant.now(relogio);
        return new Situacao(
                true,
                consentimentos.ativo(clubeId, usuarioId),
                consentimentos
                        .pendente(clubeId, usuarioId)
                        .filter(c -> c.codigoVale(agora, propriedades.codigo().maximoTentativas())));
    }

    /** Aceita o termo e manda o código ao número. Quem já está no canal continua no número atual até confirmar. */
    @Transactional
    public Situacao pedir(UUID usuarioId, String telefoneDigitado, int termoVersao) {
        exigirCanal();
        if (termoVersao != TermoDeConsentimento.VERSAO) {
            throw new ConflitoException("O texto da autorização mudou. Leia de novo antes de aceitar.");
        }
        Telefone telefone = Telefone.digitado(telefoneDigitado);
        UUID clubeId = contexto.clubeAtual();
        Instant agora = Instant.now(relogio);
        var regras = propriedades.codigo();
        if (consentimentos.pedidosDesde(clubeId, usuarioId, agora.minus(Duration.ofDays(1)))
                >= regras.maximoPedidos()) {
            throw new ConflitoException("Você já pediu muitos códigos. Tente de novo amanhã.");
        }
        consentimentos
                .pendente(clubeId, usuarioId)
                .ifPresent(p -> consentimentos.encerrar(clubeId, p.id(), Encerramento.NOVO_PEDIDO, agora));
        UUID id = UUID.randomUUID();
        String codigo = "%06d".formatted(sorteio.nextInt(1_000_000));
        consentimentos.criar(new Consentimento(
                id,
                clubeId,
                usuarioId,
                telefone,
                telefone.ultimosDigitos(),
                termoVersao,
                agora,
                resumo.resumoDoCodigo(codigo, id),
                agora.plus(regras.validade()),
                0,
                null));
        mandarCodigo(clubeId, usuarioId, telefone, codigo, agora);
        return situacao(usuarioId);
    }

    private void mandarCodigo(UUID clubeId, UUID usuarioId, Telefone telefone, String codigo, Instant agora) {
        LocalDate hoje = LocalDate.ofInstant(agora, Calendario.FUSO);
        if (envios.reservar(clubeId, hoje, propriedades.limiteDiario()).isEmpty()) {
            throw new ConflitoException("O limite de mensagens do clube acabou hoje. Tente de novo amanhã.");
        }
        String modelo = ModeloDeMensagem.CODIGO_DE_CONFIRMACAO;
        try {
            // O modelo de autenticação da Meta pede o código no texto e no botão de copiar.
            String idNoProvedor = canal.enviar(new CanalWhatsapp.Mensagem(telefone, modelo, List.of(codigo), codigo));
            envios.criar(Envio.pendente(clubeId, usuarioId, null, modelo, agora, agora)
                    .enviado(idNoProvedor, agora));
        } catch (FalhaNoWhatsappException e) {
            // A transação volta inteira: nem pedido, nem mensagem contada.
            LOG.warn("Falha ao mandar o código do WhatsApp: usuario={} codigo={}", usuarioId, e.codigo());
            throw new ServicoExternoException(
                    e.definitiva()
                            ? "O WhatsApp não aceitou este número. Confira se ele está certo e tem WhatsApp."
                            : "O WhatsApp não respondeu. Tente de novo em instantes.",
                    e);
        }
    }

    /** Código errado também grava (conta a tentativa), por isso a transação não volta. */
    @Transactional(noRollbackFor = {IllegalArgumentException.class, ConflitoException.class})
    public Situacao confirmar(UUID usuarioId, String codigo) {
        exigirCanal();
        UUID clubeId = contexto.clubeAtual();
        Instant agora = Instant.now(relogio);
        Consentimento pendente = consentimentos
                .pendente(clubeId, usuarioId)
                .filter(c -> c.codigoVale(agora, propriedades.codigo().maximoTentativas()))
                .orElseThrow(() -> new ConflitoException("O código venceu. Peça outro."));
        if (!iguais(pendente.codigoResumo(), resumo.resumoDoCodigo(codigo, pendente.id()))) {
            consentimentos.registrarTentativa(clubeId, pendente.id());
            throw new IllegalArgumentException("Código incorreto.");
        }
        consentimentos
                .ativo(clubeId, usuarioId)
                .ifPresent(a -> consentimentos.encerrar(clubeId, a.id(), Encerramento.TROCA_DE_NUMERO, agora));
        consentimentos.confirmar(clubeId, pendente.id(), agora);
        LOG.info("WhatsApp ligado: usuario={} termo={}", usuarioId, pendente.termoVersao());
        return situacao(usuarioId);
    }

    /** Vale na hora: o despacho confere o consentimento antes de cada mensagem. Sem canal, também funciona. */
    @Transactional
    public Situacao sair(UUID usuarioId) {
        UUID clubeId = contexto.clubeAtual();
        Instant agora = Instant.now(relogio);
        if (consentimentos.encerrarDoUsuario(clubeId, usuarioId, Encerramento.TELA_DE_PREFERENCIAS, agora) > 0) {
            LOG.info("WhatsApp desligado pela tela: usuario={}", usuarioId);
        }
        return situacao(usuarioId);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('GESTOR')")
    public Uso uso() {
        UUID clubeId = contexto.clubeAtual();
        LocalDate hoje = LocalDate.ofInstant(Instant.now(relogio), Calendario.FUSO);
        return new Uso(
                canal.disponivel(),
                hoje,
                envios.usadas(clubeId, hoje),
                propriedades.limiteDiario(),
                envios.porSituacao(
                        clubeId,
                        hoje.atStartOfDay(Calendario.FUSO).toInstant(),
                        hoje.plusDays(1).atStartOfDay(Calendario.FUSO).toInstant()));
    }

    private void exigirCanal() {
        if (!canal.disponivel()) {
            throw new ConflitoException("O WhatsApp não está configurado neste ambiente.");
        }
    }

    private static boolean iguais(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.US_ASCII), b.getBytes(StandardCharsets.US_ASCII));
    }
}
