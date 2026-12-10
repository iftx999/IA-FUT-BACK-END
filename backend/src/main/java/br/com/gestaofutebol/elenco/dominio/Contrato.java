package br.com.gestaofutebol.elenco.dominio;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/** Contrato vigente do atleta. Dado restrito ao perfil GESTOR. */
public record Contrato(UUID id, UUID clubeId, UUID atletaId, LocalDate inicio, LocalDate fim) {

    public Contrato {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(clubeId, "clubeId");
        Objects.requireNonNull(atletaId, "atletaId");
        Objects.requireNonNull(inicio, "inicio");
        Objects.requireNonNull(fim, "fim");
        if (fim.isBefore(inicio)) {
            throw new IllegalArgumentException("o fim do contrato não pode ser anterior ao início");
        }
    }

    public static Contrato novo(Atleta atleta, LocalDate inicio, LocalDate fim) {
        return new Contrato(UUID.randomUUID(), atleta.clubeId(), atleta.id(), inicio, fim);
    }

    public Contrato comPeriodo(LocalDate novoInicio, LocalDate novoFim) {
        return new Contrato(id, clubeId, atletaId, novoInicio, novoFim);
    }
}
