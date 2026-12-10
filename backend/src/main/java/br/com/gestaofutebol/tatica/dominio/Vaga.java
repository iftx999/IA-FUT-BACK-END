package br.com.gestaofutebol.tatica.dominio;

/**
 * Espaço de titular numa formação. {@code x} vai da lateral esquerda (0) à direita (100) e {@code y}
 * do próprio gol (0) ao gol adversário (100), em porcentagem do campo.
 */
public record Vaga(String rotulo, double x, double y) {

    public Vaga {
        if (rotulo == null || rotulo.isBlank() || rotulo.length() > 4) {
            throw new IllegalArgumentException("rótulo da vaga deve ter de 1 a 4 caracteres");
        }
        if (x < 0 || x > 100 || y < 0 || y > 100) {
            throw new IllegalArgumentException("coordenadas da vaga devem ficar entre 0 e 100");
        }
    }
}
