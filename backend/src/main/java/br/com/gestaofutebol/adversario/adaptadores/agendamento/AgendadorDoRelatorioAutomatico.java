package br.com.gestaofutebol.adversario.adaptadores.agendamento;

import br.com.gestaofutebol.adversario.aplicacao.RelatorioAutomaticoServico;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Leva o relatório automático adiante a cada {@code gf.adversario.automatico.agendador.intervalo}. */
@Component
@ConditionalOnProperty(name = "gf.adversario.automatico.agendador.ativo", havingValue = "true", matchIfMissing = true)
class AgendadorDoRelatorioAutomatico {

    private final RelatorioAutomaticoServico servico;

    AgendadorDoRelatorioAutomatico(RelatorioAutomaticoServico servico) {
        this.servico = servico;
    }

    @Scheduled(
            fixedDelayString = "${gf.adversario.automatico.agendador.intervalo:PT1M}",
            initialDelayString = "${gf.adversario.automatico.agendador.intervalo:PT1M}")
    void executar() {
        servico.avancarTodos();
    }
}
