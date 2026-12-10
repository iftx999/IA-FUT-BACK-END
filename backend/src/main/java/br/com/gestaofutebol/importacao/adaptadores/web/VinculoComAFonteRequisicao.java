package br.com.gestaofutebol.importacao.adaptadores.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public record VinculoComAFonteRequisicao(
        @Schema(description = "Id da equipe na fonte") @NotBlank @Pattern(regexp = "\\d{1,9}")
        String equipeId,

        @Schema(description = "Nome da equipe na fonte") @NotBlank @Size(max = 200)
        String equipe,

        @NotNull @Min(1900) @Max(2100) Integer temporada,

        @Schema(description = "Ids dos campeonatos na fonte") @NotEmpty @Size(max = 10)
        List<@NotBlank @Pattern(regexp = "\\d{1,9}") String> campeonatos) {}
