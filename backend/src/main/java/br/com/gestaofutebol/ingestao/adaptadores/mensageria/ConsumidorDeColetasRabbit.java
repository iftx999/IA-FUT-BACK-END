package br.com.gestaofutebol.ingestao.adaptadores.mensageria;

import br.com.gestaofutebol.ingestao.aplicacao.DistribuidorDeColetas;
import br.com.gestaofutebol.ingestao.dominio.ColetaConcluida;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Lê {@value ConfiguracaoDaFila#FILA_COLETAS}. Uma exceção faz o contêiner tentar de novo
 * ({@code spring.rabbitmq.listener.simple.retry}); esgotadas as tentativas, a mensagem é rejeitada
 * sem voltar para a fila e cai em {@code gf.ingestao.coletas.dlq}.
 */
@Component
class ConsumidorDeColetasRabbit {

    private final DistribuidorDeColetas distribuidor;

    ConsumidorDeColetasRabbit(DistribuidorDeColetas distribuidor) {
        this.distribuidor = distribuidor;
    }

    @RabbitListener(id = "consumidor-de-coletas", queues = ConfiguracaoDaFila.FILA_COLETAS)
    void receber(ColetaConcluida evento) {
        distribuidor.distribuir(evento);
    }
}
