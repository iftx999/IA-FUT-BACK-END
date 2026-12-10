package br.com.gestaofutebol.calendario.aplicacao;

import br.com.gestaofutebol.calendario.dominio.PartidaEncerrada;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Ouvinte provisório de {@link PartidaEncerrada}: só registra em log, depois do commit. Na fase 3 o
 * relatório automático do adversário passa a ouvir este evento.
 */
@Component
class RegistroDePartidaEncerrada {

    private static final Logger LOG = LoggerFactory.getLogger(RegistroDePartidaEncerrada.class);

    @TransactionalEventListener
    void aoEncerrar(PartidaEncerrada evento) {
        LOG.info(
                "Partida encerrada: partida={} clube={} placar={}x{}",
                evento.partidaId(),
                evento.clubeId(),
                evento.placar().golsMandante(),
                evento.placar().golsVisitante());
    }
}
