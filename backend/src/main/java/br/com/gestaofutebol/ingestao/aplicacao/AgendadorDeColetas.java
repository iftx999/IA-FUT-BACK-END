package br.com.gestaofutebol.ingestao.aplicacao;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Dispara o ciclo de coleta a cada {@code gf.ingestao.intervalo}. Os horários (48 h, 24 h e 2 h
 * antes do jogo) são de cada fonte e mudam pela API, sem código. Desligue com
 * {@code gf.ingestao.agendador.ativo=false} (os testes chamam o ciclo direto).
 */
@Component
@ConditionalOnProperty(name = "gf.ingestao.agendador.ativo", havingValue = "true", matchIfMissing = true)
class AgendadorDeColetas {

    private final ColetaServico coletas;

    AgendadorDeColetas(ColetaServico coletas) {
        this.coletas = coletas;
    }

    @Scheduled(fixedDelayString = "${gf.ingestao.intervalo}", initialDelayString = "${gf.ingestao.intervalo}")
    void executar() {
        coletas.executarCiclo();
    }
}
