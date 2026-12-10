package br.com.gestaofutebol.tatica.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Lugar no campo em porcentagem, como na {@link Vaga}: {@code x} da lateral esquerda (0) à direita
 * (100) e {@code y} do próprio gol (0) ao gol adversário (100). Guardado com duas casas, para reabrir
 * igual em qualquer tamanho de tela.
 */
public record Ponto(double x, double y) {

    public Ponto {
        x = normalizar(x);
        y = normalizar(y);
    }

    private static double normalizar(double valor) {
        // A negação também recusa NaN.
        if (!(valor >= 0 && valor <= 100)) {
            throw new IllegalArgumentException("a posição no campo deve ficar entre 0 e 100");
        }
        return BigDecimal.valueOf(valor).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
