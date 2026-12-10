package br.com.gestaofutebol.calendario.adaptadores.web;

import br.com.gestaofutebol.calendario.aplicacao.DadosDaPartida;
import br.com.gestaofutebol.calendario.dominio.Rodada;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import java.util.UUID;

public record PartidaRequisicao(
        @NotNull UUID competicaoId,
        @NotNull @Min(1) Integer rodada,

        @Size(max = Rodada.TAMANHO_MAXIMO_DESCRICAO) @Schema(description = "Opcional, ex.: Final")
        String descricaoRodada,

        @NotNull @Schema(description = "Data e hora com fuso, ex.: 2027-04-18T16:00:00-03:00")
        OffsetDateTime dataHora,

        @NotNull UUID mandanteId,
        @NotNull UUID visitanteId) {

    DadosDaPartida paraDados() {
        return new DadosDaPartida(competicaoId, rodada, descricaoRodada, dataHora.toInstant(), mandanteId, visitanteId);
    }
}
