package br.com.gestaofutebol.medico.adaptadores.web;

import br.com.gestaofutebol.medico.dominio.Lesao;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record LesaoRequisicao(
        @Schema(description = "Diagnóstico resumido (dado de saúde)") @NotBlank @Size(max = Lesao.TAMANHO_MAXIMO_TIPO)
        String tipo,

        @Schema(description = "Dia da lesão; não pode estar no futuro") @NotNull
        LocalDate data,

        @Schema(
                types = {"string", "null"},
                format = "date",
                description = "Omitir enquanto não houver estimativa")
        LocalDate previsaoRetorno) {}
