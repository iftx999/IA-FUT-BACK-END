package br.com.gestaofutebol.ingestao.dominio;

import java.time.Duration;

/**
 * Novas tentativas com espera crescente: {@code esperaInicial × multiplicador^(n-1)}, limitada a
 * {@code esperaMaxima}. {@code tentativas} conta a primeira.
 */
public record PoliticaDeNovaTentativa(
        int tentativas, Duration esperaInicial, double multiplicador, Duration esperaMaxima) {

    public PoliticaDeNovaTentativa {
        if (tentativas < 1) {
            throw new IllegalArgumentException("é preciso ao menos uma tentativa");
        }
        if (esperaInicial.isNegative() || esperaMaxima.isNegative()) {
            throw new IllegalArgumentException("espera negativa");
        }
        if (multiplicador < 1) {
            throw new IllegalArgumentException("o multiplicador da espera é no mínimo 1");
        }
        if (esperaMaxima.compareTo(esperaInicial) < 0) {
            throw new IllegalArgumentException("a espera máxima é menor que a inicial");
        }
    }

    /** Pode tentar de novo depois da tentativa {@code feitas} (1 = a primeira) ter falhado? */
    public boolean podeTentarDeNovo(int feitas, RuntimeException falha) {
        return feitas < tentativas && !(falha instanceof ColetaRecusadaException);
    }

    /** Espera antes da próxima, depois de {@code feitas} tentativas que falharam. */
    public Duration esperaApos(int feitas) {
        if (feitas < 1) {
            throw new IllegalArgumentException("nenhuma tentativa feita");
        }
        double nanos = esperaInicial.toNanos() * Math.pow(multiplicador, feitas - 1);
        if (nanos >= esperaMaxima.toNanos()) {
            return esperaMaxima;
        }
        return Duration.ofNanos((long) nanos);
    }
}
