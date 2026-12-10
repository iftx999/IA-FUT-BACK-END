package br.com.gestaofutebol.clube.adaptadores.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;

record CoresDoClubeRequisicao(
        @Schema(
                types = {"string", "null"},
                example = "#1B5E20",
                description = "Nula volta à identidade padrão")
        @Pattern(regexp = "#[0-9A-Fa-f]{6}")
        String corPrimaria,

        @Schema(
                types = {"string", "null"},
                example = "#F9A825")
        @Pattern(regexp = "#[0-9A-Fa-f]{6}")
        String corSecundaria) {}
