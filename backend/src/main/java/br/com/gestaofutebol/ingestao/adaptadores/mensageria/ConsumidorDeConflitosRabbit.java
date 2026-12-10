package br.com.gestaofutebol.ingestao.adaptadores.mensageria;

import br.com.gestaofutebol.ingestao.aplicacao.ConflitosRecebidos;
import br.com.gestaofutebol.ingestao.dominio.ConflitoDeFontes;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/** Lê {@value ConfiguracaoDaFila#FILA_CONFLITOS_REVISAO}: o conflito vai para o painel do analista. */
@Component
class ConsumidorDeConflitosRabbit {

    private final ConflitosRecebidos recebidos;

    ConsumidorDeConflitosRabbit(ConflitosRecebidos recebidos) {
        this.recebidos = recebidos;
    }

    @RabbitListener(id = "painel-conflitos-de-fontes", queues = ConfiguracaoDaFila.FILA_CONFLITOS_REVISAO)
    void receber(ConflitoDeFontes conflito) {
        recebidos.receber(conflito);
    }
}
