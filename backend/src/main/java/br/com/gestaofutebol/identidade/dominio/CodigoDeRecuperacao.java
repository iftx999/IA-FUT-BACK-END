package br.com.gestaofutebol.identidade.dominio;

import java.security.SecureRandom;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Códigos de uso único para quem perdeu o celular: 10 letras e números, sem os que se confundem. */
public final class CodigoDeRecuperacao {

    public static final int QUANTIDADE = 10;

    private static final String LETRAS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final int TAMANHO = 10;
    private static final SecureRandom SORTEIO = new SecureRandom();

    private CodigoDeRecuperacao() {}

    /** No formato em que a pessoa guarda: {@code ABCDE-FGHJK}. */
    public static List<String> novos() {
        Set<String> codigos = new LinkedHashSet<>();
        while (codigos.size() < QUANTIDADE) {
            StringBuilder codigo = new StringBuilder();
            for (int i = 0; i < TAMANHO; i++) {
                codigo.append(i == TAMANHO / 2 ? "-" : "").append(LETRAS.charAt(SORTEIO.nextInt(LETRAS.length())));
            }
            codigos.add(codigo.toString());
        }
        return List.copyOf(codigos);
    }

    /** Sem espaço, traço nem diferença entre maiúscula e minúscula. */
    public static String normalizar(String digitado) {
        return digitado == null ? "" : digitado.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
    }
}
