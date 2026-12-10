package br.com.gestaofutebol.alertas.adaptadores.mensageria;

import br.com.gestaofutebol.alertas.aplicacao.ReceptorDeEventos;
import br.com.gestaofutebol.ingestao.dominio.ColetaFalhou;
import br.com.gestaofutebol.ingestao.dominio.ConflitoDeFontes;
import java.util.Optional;
import java.util.UUID;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

/** Falhas de coleta e conflitos entre fontes, das filas da ingestão. O id do evento vem no corpo. */
@Component
class ConsumidorDeFalhasDeColetaRabbit {

    private final ReceptorDeEventos receptor;

    ConsumidorDeFalhasDeColetaRabbit(ReceptorDeEventos receptor) {
        this.receptor = receptor;
    }

    @RabbitListener(id = "alertas-falhas-de-coleta", queues = ConfiguracaoDasFilasDeAlertas.FILA_FALHAS_DE_COLETA)
    void falha(ColetaFalhou e) {
        receptor.receber(e);
    }

    @RabbitListener(id = "alertas-conflitos-de-fontes", queues = ConfiguracaoDasFilasDeAlertas.FILA_CONFLITOS)
    void conflito(@Payload ConflitoDeFontes e, @Header(name = AmqpHeaders.MESSAGE_ID, required = false) String id) {
        receptor.receber(eventoId(id).orElse(e.eventoId()), e);
    }

    /**
     * Conflito que sai pela caixa de saída (T015) traz o id do evento gravado como messageId; é ele que a
     * caixa de saída confere. Sem messageId, vale o id do corpo.
     */
    private static Optional<UUID> eventoId(String id) {
        try {
            return Optional.ofNullable(id).map(UUID::fromString);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
