package br.com.gestaofutebol.compartilhado.adaptadores.mensageria;

import br.com.gestaofutebol.compartilhado.aplicacao.EntregaDeEventos;
import br.com.gestaofutebol.compartilhado.aplicacao.PropriedadesDosEventos;
import br.com.gestaofutebol.compartilhado.aplicacao.SaidaDeEventos;
import java.nio.charset.StandardCharsets;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/**
 * Manda o JSON gravado na caixa de saída como está, com o nome do evento como chave de roteamento e
 * tipo ({@code __TypeId__}). O {@code messageId} é o id do evento: é por ele que os consumidores
 * reconhecem uma entrega repetida.
 */
@Component
class EntregaDeEventosRabbit implements EntregaDeEventos {

    private final RabbitTemplate rabbit;
    private final PropriedadesDosEventos propriedades;

    EntregaDeEventosRabbit(RabbitTemplate rabbit, PropriedadesDosEventos propriedades) {
        this.rabbit = rabbit;
        this.propriedades = propriedades;
    }

    @Override
    public void entregar(SaidaDeEventos.EventoGravado evento) {
        var mensagem = MessageBuilder.withBody(evento.conteudo().getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setContentEncoding(StandardCharsets.UTF_8.name())
                .setMessageId(evento.id().toString())
                .setHeader("__TypeId__", evento.nome())
                .setHeader("clubeId", evento.clubeId().toString())
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                .build();
        rabbit.invoke(operacoes -> {
            operacoes.send(ConfiguracaoDeMensageria.EXCHANGE_EVENTOS, evento.nome(), mensagem);
            operacoes.waitForConfirmsOrDie(propriedades.confirmacaoDoBroker().toMillis());
            return null;
        });
    }
}
