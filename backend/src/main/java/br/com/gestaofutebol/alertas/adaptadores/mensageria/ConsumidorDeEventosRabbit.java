package br.com.gestaofutebol.alertas.adaptadores.mensageria;

import br.com.gestaofutebol.adversario.dominio.EscalacaoProvavelAlterada;
import br.com.gestaofutebol.adversario.dominio.RelatorioAutomaticoPendente;
import br.com.gestaofutebol.adversario.dominio.RelatorioAutomaticoPublicado;
import br.com.gestaofutebol.alertas.aplicacao.ReceptorDeEventos;
import br.com.gestaofutebol.calendario.dominio.TabelaDivergente;
import br.com.gestaofutebol.disciplina.dominio.SituacaoDisciplinarAlterada;
import br.com.gestaofutebol.fadiga.dominio.FadigaAlterada;
import br.com.gestaofutebol.medico.dominio.LesaoAlterada;
import br.com.gestaofutebol.verificacao.dominio.FatosEmConflito;
import java.util.UUID;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitHandler;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

/**
 * Lê {@value ConfiguracaoDasFilasDeAlertas#FILA_EVENTOS}. O {@code messageId} é o id do evento na
 * caixa de saída: é ele que torna o consumo idempotente. Uma exceção faz o contêiner tentar de novo;
 * esgotadas as tentativas, a mensagem vai para a fila de mensagens mortas.
 */
@Component
@RabbitListener(id = "consumidor-de-alertas", queues = ConfiguracaoDasFilasDeAlertas.FILA_EVENTOS)
class ConsumidorDeEventosRabbit {

    private final ReceptorDeEventos receptor;

    ConsumidorDeEventosRabbit(ReceptorDeEventos receptor) {
        this.receptor = receptor;
    }

    @RabbitHandler
    void disciplina(
            @Payload SituacaoDisciplinarAlterada e,
            @Header(name = AmqpHeaders.MESSAGE_ID, required = false) String id) {
        receptor.receber(eventoId(id), e);
    }

    @RabbitHandler
    void lesao(@Payload LesaoAlterada e, @Header(name = AmqpHeaders.MESSAGE_ID, required = false) String id) {
        receptor.receber(eventoId(id), e);
    }

    @RabbitHandler
    void fadiga(@Payload FadigaAlterada e, @Header(name = AmqpHeaders.MESSAGE_ID, required = false) String id) {
        receptor.receber(eventoId(id), e);
    }

    @RabbitHandler
    void tabela(@Payload TabelaDivergente e, @Header(name = AmqpHeaders.MESSAGE_ID, required = false) String id) {
        receptor.receber(eventoId(id), e);
    }

    @RabbitHandler
    void fatos(@Payload FatosEmConflito e, @Header(name = AmqpHeaders.MESSAGE_ID, required = false) String id) {
        receptor.receber(eventoId(id), e);
    }

    @RabbitHandler
    void relatorio(
            @Payload RelatorioAutomaticoPublicado e,
            @Header(name = AmqpHeaders.MESSAGE_ID, required = false) String id) {
        receptor.receber(eventoId(id), e);
    }

    @RabbitHandler
    void pendencia(
            @Payload RelatorioAutomaticoPendente e,
            @Header(name = AmqpHeaders.MESSAGE_ID, required = false) String id) {
        receptor.receber(eventoId(id), e);
    }

    @RabbitHandler
    void escalacao(
            @Payload EscalacaoProvavelAlterada e, @Header(name = AmqpHeaders.MESSAGE_ID, required = false) String id) {
        receptor.receber(eventoId(id), e);
    }

    private static UUID eventoId(String id) {
        try {
            return UUID.fromString(id);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new AmqpRejectAndDontRequeueException("mensagem sem id de evento válido: " + id);
        }
    }
}
