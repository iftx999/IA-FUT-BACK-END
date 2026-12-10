package br.com.gestaofutebol.adversario.adaptadores.agendamento;

import br.com.gestaofutebol.adversario.aplicacao.MonitorDaEscalacaoProvavel;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Compara a escalação provável a cada {@code gf.adversario.escalacao-provavel.monitor.intervalo}. */
@Component
@ConditionalOnProperty(
        name = "gf.adversario.escalacao-provavel.monitor.ativo",
        havingValue = "true",
        matchIfMissing = true)
class AgendadorDaEscalacaoProvavel {

    private final MonitorDaEscalacaoProvavel monitor;

    AgendadorDaEscalacaoProvavel(MonitorDaEscalacaoProvavel monitor) {
        this.monitor = monitor;
    }

    @Scheduled(
            fixedDelayString = "${gf.adversario.escalacao-provavel.monitor.intervalo:PT5M}",
            initialDelayString = "${gf.adversario.escalacao-provavel.monitor.intervalo:PT5M}")
    void executar() {
        monitor.reavaliarTodos();
    }
}
