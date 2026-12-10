package br.com.gestaofutebol.fadiga.aplicacao;

import br.com.gestaofutebol.carga.dominio.CargaAlterada;
import br.com.gestaofutebol.fadiga.dominio.RegrasDeFadigaAlteradas;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Reavalia a fadiga do clube depois do commit de carga, minutos ou regras, fora da requisição. Uma
 * falha aqui não desfaz o lançamento: a próxima reavaliação periódica corrige.
 */
@Component
class GatilhosDaFadiga {

    private static final Logger LOG = LoggerFactory.getLogger(GatilhosDaFadiga.class);

    private final MonitorDeFadiga monitor;

    GatilhosDaFadiga(MonitorDeFadiga monitor) {
        this.monitor = monitor;
    }

    @Async
    @TransactionalEventListener
    void aoAlterarCarga(CargaAlterada e) {
        reavaliar(e.clubeId());
    }

    @Async
    @TransactionalEventListener
    void aoAlterarRegras(RegrasDeFadigaAlteradas e) {
        reavaliar(e.clubeId());
    }

    private void reavaliar(java.util.UUID clubeId) {
        try {
            monitor.reavaliar(clubeId);
        } catch (RuntimeException ex) {
            LOG.error("Reavaliação da fadiga do clube {} falhou", clubeId, ex);
        }
    }
}
