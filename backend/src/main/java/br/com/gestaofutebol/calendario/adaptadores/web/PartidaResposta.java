package br.com.gestaofutebol.calendario.adaptadores.web;

import br.com.gestaofutebol.calendario.aplicacao.PartidaDetalhada;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.Placar;
import br.com.gestaofutebol.calendario.dominio.SituacaoPartida;
import br.com.gestaofutebol.clube.adaptadores.web.TimeResposta;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

public record PartidaResposta(
        UUID id,
        CompeticaoResumoResposta competicao,
        RodadaResposta rodada,
        @Schema(description = "Data e hora do jogo (UTC)") Instant dataHora,
        TimeResposta mandante,
        TimeResposta visitante,
        SituacaoPartida situacao,

        @Schema(
                types = {"integer", "null"},
                description = "Nulo antes de a partida começar")
        Integer golsMandante,

        @Schema(
                types = {"integer", "null"},
                description = "Nulo antes de a partida começar")
        Integer golsVisitante,

        @Schema(
                description = "Situação e placar lançados à mão e ainda não conferidos por uma fonte. Não é dado"
                        + " oficial")
        boolean resultadoManual) {

    public record CompeticaoResumoResposta(UUID id, String nome) {}

    public record RodadaResposta(
            int numero,

            @Schema(
                    types = {"string", "null"},
                    description = "Ex.: Quartas de final")
            String descricao) {}

    public static PartidaResposta de(PartidaDetalhada d) {
        Partida p = d.partida();
        return new PartidaResposta(
                p.id(),
                new CompeticaoResumoResposta(d.competicao().id(), d.competicao().nome()),
                new RodadaResposta(d.rodada().numero(), d.rodada().descricao()),
                p.dataHora(),
                TimeResposta.de(d.mandante()),
                TimeResposta.de(d.visitante()),
                p.situacao(),
                p.placarOpcional().map(Placar::golsMandante).orElse(null),
                p.placarOpcional().map(Placar::golsVisitante).orElse(null),
                p.resultadoManual());
    }
}
