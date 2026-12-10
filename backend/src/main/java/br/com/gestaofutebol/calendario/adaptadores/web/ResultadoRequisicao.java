package br.com.gestaofutebol.calendario.adaptadores.web;

import br.com.gestaofutebol.calendario.dominio.Placar;
import br.com.gestaofutebol.calendario.dominio.SituacaoPartida;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Situação e placar. O placar vai completo (os dois lados) ou não vai. */
public record ResultadoRequisicao(
        @NotNull SituacaoPartida situacao,

        @Min(0) @Max(99) @Schema(types = {"integer", "null"})
        Integer golsMandante,

        @Min(0) @Max(99) @Schema(types = {"integer", "null"})
        Integer golsVisitante) {

    Placar placar() {
        if (golsMandante == null && golsVisitante == null) {
            return null;
        }
        if (golsMandante == null || golsVisitante == null) {
            throw new IllegalArgumentException("informe os gols dos dois times");
        }
        return new Placar(golsMandante, golsVisitante);
    }
}
