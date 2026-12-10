package br.com.gestaofutebol.alertas.aplicacao;

import br.com.gestaofutebol.alertas.dominio.Notificacoes;
import br.com.gestaofutebol.alertas.dominio.whatsapp.Consentimento;
import br.com.gestaofutebol.alertas.dominio.whatsapp.Consentimentos;
import br.com.gestaofutebol.alertas.dominio.whatsapp.Envio;
import br.com.gestaofutebol.alertas.dominio.whatsapp.Envios;
import br.com.gestaofutebol.alertas.dominio.whatsapp.SituacaoDoEnvio;
import br.com.gestaofutebol.alertas.dominio.whatsapp.Telefone;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** O que volta do provedor depois do envio: entrega, leitura, falha e o pedido de saída do usuário. */
@Service
public class RetornosDoWhatsapp {

    private static final Logger LOG = LoggerFactory.getLogger(RetornosDoWhatsapp.class);
    private static final Set<String> SAIDA = Set.of("SAIR", "PARAR", "STOP", "CANCELAR");

    private final Envios envios;
    private final Consentimentos consentimentos;
    private final Notificacoes notificacoes;
    private final ContextoDeClube contexto;
    private final TransactionTemplate transacao;
    private final Clock relogio;

    public RetornosDoWhatsapp(
            Envios envios,
            Consentimentos consentimentos,
            Notificacoes notificacoes,
            ContextoDeClube contexto,
            PlatformTransactionManager transacoes,
            Clock relogio) {
        this.envios = envios;
        this.consentimentos = consentimentos;
        this.notificacoes = notificacoes;
        this.contexto = contexto;
        this.transacao = new TransactionTemplate(transacoes);
        this.relogio = relogio;
    }

    public static boolean pedeParaSair(String texto) {
        return SAIDA.contains(texto.strip().replaceAll("[.!]+$", "").toUpperCase(Locale.ROOT));
    }

    /** Idempotente e fora de ordem: só vale o que avança. Mensagem desconhecida é ignorada. */
    public void situacao(String idNoProvedor, SituacaoDoEnvio nova, String motivo) {
        envios.clubeDoEnvio(idNoProvedor)
                .ifPresent(clube -> contexto.executarComo(clube, () -> {
                    transacao.executeWithoutResult(status -> aplicar(clube, idNoProvedor, nova, motivo));
                    return null;
                }));
    }

    private void aplicar(UUID clubeId, String idNoProvedor, SituacaoDoEnvio nova, String motivo) {
        Envio envio = envios.porIdNoProvedor(clubeId, idNoProvedor).orElse(null);
        if (envio == null || !envio.situacao().podeVirar(nova)) {
            return;
        }
        envios.atualizar(envio.retorno(nova, motivo, Instant.now(relogio)));
        if (nova == SituacaoDoEnvio.FALHOU) {
            LOG.warn("WhatsApp não entregue: envio={} usuario={} codigo={}", envio.id(), envio.usuarioId(), motivo);
            if (envio.notificacaoId() != null) {
                notificacoes.mostrarNoPainel(clubeId, envio.notificacaoId());
            }
        }
    }

    /** O usuário respondeu SAIR: vale para todos os clubes em que este número está. */
    public void sair(Telefone telefone) {
        for (UUID clube : consentimentos.clubesDoTelefone(telefone)) {
            Integer encerrados = contexto.executarComo(
                    clube,
                    () -> transacao.execute(status -> consentimentos.encerrarDoTelefone(
                            clube, telefone, Consentimento.Encerramento.RESPOSTA_NO_WHATSAPP, Instant.now(relogio))));
            LOG.info("Saída do WhatsApp por resposta: clube={} consentimentos={}", clube, encerrados);
        }
    }
}
