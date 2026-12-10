package br.com.gestaofutebol.alertas.adaptadores.web;

import br.com.gestaofutebol.alertas.dominio.TipoAlerta;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalTime;
import java.util.List;

record PreferenciasRequisicao(
        @NotNull @Size(max = 20) List<@Valid @NotNull PreferenciaDeTipo> tipos,

        @Schema(
                types = {"string", "null"},
                format = "time",
                description = "Omitir os dois para não ter horário silencioso")
        LocalTime silencioInicio,

        @Schema(
                types = {"string", "null"},
                format = "time")
        LocalTime silencioFim) {

    record PreferenciaDeTipo(@NotNull TipoAlerta tipo, boolean painel, boolean email, boolean whatsapp) {}
}
