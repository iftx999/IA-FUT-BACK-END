package br.com.gestaofutebol.calendario.adaptadores.web;

import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.RegulamentoDisciplinar;
import br.com.gestaofutebol.calendario.dominio.TipoCompeticao;
import br.com.gestaofutebol.clube.dominio.Serie;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CompeticaoRequisicao(
        @NotBlank @Size(max = Competicao.TAMANHO_MAXIMO_NOME)
        String nome,

        @Schema(
                types = {"string", "null"},
                allowableValues = {"A", "B"},
                description = "Omitir em competições sem série")
        Serie serie,

        @NotNull @Min(Competicao.TEMPORADA_MINIMA) @Max(Competicao.TEMPORADA_MAXIMA)
        Integer temporada,

        @NotNull TipoCompeticao tipo,

        @Schema(description = "Amarelos acumulados que geram suspensão. Padrão: 3")
        @Min(1)
        @Max(RegulamentoDisciplinar.MAXIMO)
        Integer amarelosParaSuspensao,

        @Schema(description = "Jogos de suspensão por expulsão. Padrão: 1") @Min(0) @Max(RegulamentoDisciplinar.MAXIMO)
        Integer jogosPorVermelho,

        @Schema(
                types = {"integer", "null"},
                description =
                        "Rodada a partir da qual os amarelos voltam a zero (ex.: mudança de fase). Omitir se não houver.")
        @Min(1)
        Integer zerarAmarelosNaRodada) {

    /** Campos omitidos assumem o padrão. */
    RegulamentoDisciplinar regulamento() {
        RegulamentoDisciplinar padrao = RegulamentoDisciplinar.PADRAO;
        return new RegulamentoDisciplinar(
                amarelosParaSuspensao != null ? amarelosParaSuspensao : padrao.amarelosParaSuspensao(),
                jogosPorVermelho != null ? jogosPorVermelho : padrao.jogosPorVermelho(),
                zerarAmarelosNaRodada);
    }
}
