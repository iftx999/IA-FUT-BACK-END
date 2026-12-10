package br.com.gestaofutebol.identidade.dominio;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Quantas tentativas cabem numa janela de tempo. */
public record LimiteDeTentativas(int maximo, Duration janela) {

    public LimiteDeTentativas {
        if (maximo < 1) {
            throw new IllegalArgumentException("maximo deve ser pelo menos 1");
        }
        if (janela == null || janela.isNegative() || janela.isZero()) {
            throw new IllegalArgumentException("janela deve ser positiva");
        }
    }

    /**
     * @param recentes tentativas dentro da janela, da mais nova para a mais antiga
     * @return quanto falta para poder tentar de novo, ou vazio se ainda cabe
     */
    public Optional<Duration> espera(List<Instant> recentes, Instant agora) {
        if (recentes.size() < maximo) {
            return Optional.empty();
        }
        Duration falta = Duration.between(agora, recentes.get(maximo - 1).plus(janela));
        return falta.isPositive() ? Optional.of(falta) : Optional.empty();
    }
}
