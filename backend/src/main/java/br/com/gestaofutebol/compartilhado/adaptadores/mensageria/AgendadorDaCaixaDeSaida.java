package br.com.gestaofutebol.compartilhado.adaptadores.mensageria;

import br.com.gestaofutebol.compartilhado.aplicacao.CaixaDeSaida;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Publica de novo, a cada {@code gf.eventos.intervalo}, os eventos que o broker não confirmou. */
@Component
@ConditionalOnProperty(name = "gf.eventos.agendador.ativo", havingValue = "true", matchIfMissing = true)
class AgendadorDaCaixaDeSaida {

    private final CaixaDeSaida caixa;

    AgendadorDaCaixaDeSaida(CaixaDeSaida caixa) {
        this.caixa = caixa;
    }

    @Scheduled(fixedDelayString = "${gf.eventos.intervalo}", initialDelayString = "${gf.eventos.intervalo}")
    void executar() {
        caixa.republicarPendentes();
    }
}
