package br.com.gestaofutebol.calendario.adaptadores.web;

import br.com.gestaofutebol.calendario.dominio.CorDaZona;
import br.com.gestaofutebol.calendario.dominio.CriterioDeDesempate;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

record RegrasDaClassificacaoRequisicao(
        @NotNull @Size(max = 10) List<@NotNull CriterioDeDesempate> criterios,
        @NotNull @Size(max = 10) List<@Valid @NotNull Zona> zonas) {

    record Zona(
            @Min(1) @Max(100) int inicio,
            @Min(1) @Max(100) int fim,
            @NotBlank @Size(max = 40) String nome,
            @NotNull CorDaZona cor) {}
}
