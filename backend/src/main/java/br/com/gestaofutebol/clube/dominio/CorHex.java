package br.com.gestaofutebol.clube.dominio;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/** Cor no formato #RRGGBB, guardada em maiúsculas. */
public record CorHex(String valor) {

    private static final Pattern FORMATO = Pattern.compile("#[0-9A-F]{6}");

    public CorHex {
        valor = Objects.requireNonNull(valor, "cor").strip().toUpperCase(Locale.ROOT);
        if (!FORMATO.matcher(valor).matches()) {
            throw new IllegalArgumentException("cor inválida: use o formato #RRGGBB");
        }
    }

    /** Nulo ou vazio vira nulo (cor padrão do app). */
    public static CorHex opcional(String texto) {
        return texto == null || texto.isBlank() ? null : new CorHex(texto);
    }
}
