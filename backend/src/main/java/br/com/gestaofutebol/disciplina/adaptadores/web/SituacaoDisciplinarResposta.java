package br.com.gestaofutebol.disciplina.adaptadores.web;

import br.com.gestaofutebol.disciplina.aplicacao.SituacaoNaCompeticao;
import br.com.gestaofutebol.disciplina.dominio.EstadoDisciplinar;
import br.com.gestaofutebol.elenco.adaptadores.web.AtletaResumoResposta;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

public record SituacaoDisciplinarResposta(
        AtletaResumoResposta atleta,
        UUID competicaoId,
        String competicaoNome,

        @Schema(description = "Limite do regulamento da competição")
        int amarelosParaSuspensao,

        EstadoDisciplinar estado,

        @Schema(description = "Amarelos que contam para a próxima suspensão")
        int amarelosAcumulados,

        @Schema(description = "Jogos de suspensão ainda a cumprir")
        int jogosDeSuspensao,

        @Schema(description = "Total de amarelos na competição")
        int amarelos,

        @Schema(description = "Total de vermelhos na competição")
        int vermelhos) {

    static SituacaoDisciplinarResposta de(SituacaoNaCompeticao s) {
        return new SituacaoDisciplinarResposta(
                AtletaResumoResposta.de(s.atleta()),
                s.competicao().id(),
                s.competicao().nome(),
                s.competicao().regulamento().amarelosParaSuspensao(),
                s.situacao().estado(),
                s.situacao().amarelosAcumulados(),
                s.situacao().jogosDeSuspensao(),
                s.amarelos(),
                s.vermelhos());
    }
}
