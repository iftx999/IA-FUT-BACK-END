package br.com.gestaofutebol.compartilhado.aplicacao;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

/**
 * Caixa de saída (ADR 0010). O evento de integração é gravado na transação de quem o publica; depois
 * do commit, sai para o broker. Se o broker não confirmar (fora do ar, processo caiu), o agendador
 * publica de novo: a entrega é "pelo menos uma vez", e os consumidores são idempotentes.
 */
@Service
public class CaixaDeSaida {

    private static final Logger LOG = LoggerFactory.getLogger(CaixaDeSaida.class);

    private final SaidaDeEventos saida;
    private final EntregaDeEventos entrega;
    private final ContextoDeClube contexto;
    private final TransactionTemplate transacao;
    private final JsonMapper json;
    private final PropriedadesDosEventos propriedades;
    private final Clock relogio;
    private final ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor();

    public CaixaDeSaida(
            SaidaDeEventos saida,
            EntregaDeEventos entrega,
            ContextoDeClube contexto,
            PlatformTransactionManager transacoes,
            JsonMapper json,
            PropriedadesDosEventos propriedades,
            Clock relogio) {
        this.saida = saida;
        this.entrega = entrega;
        this.contexto = contexto;
        this.transacao = new TransactionTemplate(transacoes);
        this.transacao.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.json = json;
        this.propriedades = propriedades;
        this.relogio = relogio;
    }

    /** Grava na transação corrente; a entrega ao broker fica para depois do commit. */
    public void gravar(EventoDeIntegracao evento) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("evento de integração fora de transação: " + evento.nomeDoEvento());
        }
        var gravado = new SaidaDeEventos.EventoGravado(
                UUID.randomUUID(), evento.clubeId(), evento.nomeDoEvento(), json.writeValueAsString(evento));
        saida.gravar(gravado, Instant.now(relogio));
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                threads.execute(() -> entregar(gravado.clubeId(), gravado.id()));
            }
        });
    }

    /** @return {@code true} se o broker confirmou agora (falso: já publicado ou falhou) */
    public boolean entregar(UUID clubeId, UUID eventoId) {
        try {
            Optional<SaidaDeEventos.EventoGravado> evento =
                    contexto.executarComo(clubeId, () -> transacao.execute(s -> saida.pendente(clubeId, eventoId)));
            if (evento == null || evento.isEmpty()) {
                return false;
            }
            entrega.entregar(evento.get());
            contexto.executarComo(clubeId, () -> {
                transacao.executeWithoutResult(s -> saida.marcarPublicado(eventoId, Instant.now(relogio)));
                return null;
            });
            return true;
        } catch (RuntimeException e) {
            LOG.warn("Evento {} do clube {} não chegou ao broker; o agendador tenta de novo", eventoId, clubeId, e);
            return false;
        }
    }

    /** Publica de novo o que o broker não confirmou. @return quantos foram confirmados agora */
    public int republicarPendentes() {
        Instant antes = Instant.now(relogio).minus(propriedades.republicarApos());
        int publicados = 0;
        for (UUID clubeId : saida.clubesComPendentes(antes)) {
            List<SaidaDeEventos.EventoGravado> pendentes =
                    contexto.executarComo(clubeId, () -> transacao.execute(s -> saida.pendentes(clubeId, antes)));
            for (var evento : pendentes == null ? List.<SaidaDeEventos.EventoGravado>of() : pendentes) {
                if (entregar(clubeId, evento.id())) {
                    publicados++;
                }
            }
        }
        return publicados;
    }

    @jakarta.annotation.PreDestroy
    void encerrar() {
        threads.shutdown();
    }
}
