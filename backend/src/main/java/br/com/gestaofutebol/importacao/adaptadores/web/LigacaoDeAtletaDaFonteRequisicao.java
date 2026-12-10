package br.com.gestaofutebol.importacao.adaptadores.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** Atleta que já estava no elenco e é o mesmo da fonte. */
public record LigacaoDeAtletaDaFonteRequisicao(
        @Schema(description = "Temporada da lista (para devolver a linha atualizada)") @NotNull @Min(1900) @Max(2100)
        Integer temporada,

        @Schema(description = "Atleta do elenco") @NotNull UUID atletaId) {}
