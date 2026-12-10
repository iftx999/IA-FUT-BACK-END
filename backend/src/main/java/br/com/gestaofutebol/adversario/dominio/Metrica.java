package br.com.gestaofutebol.adversario.dominio;

import java.util.List;
import java.util.Objects;

/**
 * Valor calculado e os dados de onde ele saiu. Sem dado, {@code valor} é nulo (ou lista vazia) e
 * {@code semDado} diz por quê: a métrica nunca é estimada.
 *
 * @param origens partidas e fatos usados no cálculo
 */
public record Metrica<T>(T valor, String semDado, List<Origem> origens) {

    public Metrica {
        Objects.requireNonNull(origens, "origens");
        origens = List.copyOf(origens);
        if ((semDado == null) == (valor == null)) {
            throw new IllegalArgumentException("a métrica tem valor ou motivo de não ter, nunca os dois");
        }
    }

    public static <T> Metrica<T> de(T valor, List<Origem> origens) {
        return new Metrica<>(Objects.requireNonNull(valor, "valor"), null, origens);
    }

    public static <T> Metrica<T> semDado(String motivo) {
        return new Metrica<>(null, Objects.requireNonNull(motivo, "motivo"), List.of());
    }

    public boolean temDado() {
        return semDado == null;
    }
}
