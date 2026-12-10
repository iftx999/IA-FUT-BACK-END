package br.com.gestaofutebol.identidade.aplicacao;

import java.time.Duration;

/** Limite de tentativas atingido (HTTP 429). A mensagem não diz se o e-mail existe. */
public class MuitasTentativasException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final Duration espera;

    public MuitasTentativasException(Duration espera) {
        super("Muitas tentativas. Tente de novo em " + emMinutos(espera) + ".");
        this.espera = espera;
    }

    public Duration espera() {
        return espera;
    }

    private static String emMinutos(Duration espera) {
        long minutos = Math.max(1, (espera.toSeconds() + 59) / 60);
        return minutos == 1 ? "1 minuto" : minutos + " minutos";
    }
}
