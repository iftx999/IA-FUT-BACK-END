package br.com.gestaofutebol.ingestao.adaptadores.mensageria;

import br.com.gestaofutebol.ingestao.dominio.ColetaConcluida;
import br.com.gestaofutebol.ingestao.dominio.EventoDeColeta;
import br.com.gestaofutebol.ingestao.dominio.PublicadorDeColetas;
import java.time.Duration;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Publica com confirmação do broker ({@code publisher-confirm-type: simple}): só retorna quando o
 * RabbitMQ gravou a mensagem. O {@code messageId} é o id do evento.
 */
@Component
class PublicadorDeColetasRabbit implements PublicadorDeColetas {

    private final RabbitTemplate rabbit;
    private final Duration esperaDaConfirmacao;

    PublicadorDeColetasRabbit(
            RabbitTemplate rabbit, @Value("${gf.ingestao.confirmacao-do-broker:PT5S}") Duration esperaDaConfirmacao) {
        this.rabbit = rabbit;
        this.esperaDaConfirmacao = esperaDaConfirmacao;
    }

    @Override
    public void publicar(EventoDeColeta evento) {
        String chave = evento instanceof ColetaConcluida
                ? ConfiguracaoDaFila.CHAVE_CONCLUIDA
                : ConfiguracaoDaFila.CHAVE_FALHOU;
        rabbit.invoke(operacoes -> {
            operacoes.convertAndSend(ConfiguracaoDaFila.EXCHANGE, chave, evento, mensagem -> {
                mensagem.getMessageProperties().setMessageId(evento.eventoId().toString());
                mensagem.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                return mensagem;
            });
            operacoes.waitForConfirmsOrDie(esperaDaConfirmacao.toMillis());
            return null;
        });
    }
}
