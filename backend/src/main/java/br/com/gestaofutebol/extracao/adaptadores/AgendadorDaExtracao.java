package br.com.gestaofutebol.extracao.adaptadores;

import br.com.gestaofutebol.extracao.aplicacao.ExtratorDeFatos;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Extrai os textos pendentes a cada {@code gf.extracao.agendador.intervalo}. */
@Component
@ConditionalOnProperty(name = "gf.extracao.agendador.ativo", havingValue = "true", matchIfMissing = true)
class AgendadorDaExtracao {

    private final ExtratorDeFatos extrator;

    AgendadorDaExtracao(ExtratorDeFatos extrator) {
        this.extrator = extrator;
    }

    @Scheduled(
            fixedDelayString = "${gf.extracao.agendador.intervalo}",
            initialDelayString = "${gf.extracao.agendador.intervalo}")
    void executar() {
        extrator.extrairPendentes();
    }
}
