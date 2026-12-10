package br.com.gestaofutebol.calendario.adaptadores.web;

import br.com.gestaofutebol.calendario.aplicacao.ClassificacaoServico;
import br.com.gestaofutebol.clube.adaptadores.web.TimeResposta;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** Ficha do time numa competição: os jogos dele gravados pelo clube. */
public record DesempenhoDoTimeResposta(
        TimeResposta time,
        PartidaResposta.CompeticaoResumoResposta competicao,

        @Schema(description = "Jogos do time na competição, em ordem de data")
        List<PartidaResposta> partidas) {

    static DesempenhoDoTimeResposta de(ClassificacaoServico.Desempenho d) {
        return new DesempenhoDoTimeResposta(
                TimeResposta.de(d.time()),
                new PartidaResposta.CompeticaoResumoResposta(
                        d.competicao().id(), d.competicao().nome()),
                d.partidas().stream().map(PartidaResposta::de).toList());
    }
}
