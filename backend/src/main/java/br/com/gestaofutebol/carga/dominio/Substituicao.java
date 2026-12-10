package br.com.gestaofutebol.carga.dominio;

import java.util.Objects;
import java.util.UUID;

/** No minuto {@code minuto}, {@code saiId} deixa o campo e {@code entraId} entra. */
public record Substituicao(int minuto, UUID saiId, UUID entraId) {

    public Substituicao {
        Objects.requireNonNull(saiId, "saiId");
        Objects.requireNonNull(entraId, "entraId");
        if (saiId.equals(entraId)) {
            throw new IllegalArgumentException("o atleta que sai e o que entra precisam ser diferentes");
        }
        if (minuto < 0) {
            throw new IllegalArgumentException("minuto inválido");
        }
    }
}
