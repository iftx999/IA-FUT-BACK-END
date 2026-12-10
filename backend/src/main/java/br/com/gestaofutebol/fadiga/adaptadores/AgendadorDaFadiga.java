package br.com.gestaofutebol.fadiga.adaptadores;

import br.com.gestaofutebol.fadiga.aplicacao.MonitorDeFadiga;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Reavalia a fadiga de todos os clubes a cada {@code gf.fadiga.monitor.intervalo}: a janela das regras
 * anda com o tempo, então o nível muda mesmo sem lançamento novo.
 */
@Component
@ConditionalOnProperty(name = "gf.fadiga.monitor.ativo", havingValue = "true", matchIfMissing = true)
class AgendadorDaFadiga {

    private final MonitorDeFadiga monitor;

    AgendadorDaFadiga(MonitorDeFadiga monitor) {
        this.monitor = monitor;
    }

    @Scheduled(
            fixedDelayString = "${gf.fadiga.monitor.intervalo}",
            initialDelayString = "${gf.fadiga.monitor.intervalo}")
    void executar() {
        monitor.reavaliarTodos();
    }
}
