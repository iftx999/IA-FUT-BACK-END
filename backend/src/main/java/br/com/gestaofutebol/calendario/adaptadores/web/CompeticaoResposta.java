package br.com.gestaofutebol.calendario.adaptadores.web;

import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.TipoCompeticao;
import br.com.gestaofutebol.clube.dominio.Serie;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

public record CompeticaoResposta(
        UUID id,
        String nome,

        @Schema(
                types = {"string", "null"},
                allowableValues = {"A", "B"},
                description = "Nulo em competições sem série")
        Serie serie,

        int temporada,
        TipoCompeticao tipo,
        int amarelosParaSuspensao,
        int jogosPorVermelho,

        @Schema(
                types = {"integer", "null"},
                description = "Nulo se os amarelos não zeram durante a competição")
        Integer zerarAmarelosNaRodada) {

    static CompeticaoResposta de(Competicao c) {
        return new CompeticaoResposta(
                c.id(),
                c.nome(),
                c.serie(),
                c.temporada(),
                c.tipo(),
                c.regulamento().amarelosParaSuspensao(),
                c.regulamento().jogosPorVermelho(),
                c.regulamento().zerarAmarelosNaRodada());
    }
}
