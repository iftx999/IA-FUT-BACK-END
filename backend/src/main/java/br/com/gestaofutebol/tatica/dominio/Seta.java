package br.com.gestaofutebol.tatica.dominio;

import java.util.Objects;
import java.util.UUID;

/** Movimentação de um titular: sai de onde ele está e vai até {@code destino}. */
public record Seta(UUID atletaId, Funcao funcao, Ponto destino) {

    public enum Funcao {
        /** Deslocamento sem bola ou troca de posição. */
        DESLOCAMENTO,
        /** Apoio ao ataque, como o lateral que sobe. */
        APOIO,
        /** Marcação, como o volante que acompanha o meia. */
        MARCACAO
    }

    public Seta {
        Objects.requireNonNull(atletaId);
        Objects.requireNonNull(funcao);
        Objects.requireNonNull(destino);
    }
}
