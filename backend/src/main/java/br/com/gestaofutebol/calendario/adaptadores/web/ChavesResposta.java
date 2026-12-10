package br.com.gestaofutebol.calendario.adaptadores.web;

import br.com.gestaofutebol.calendario.aplicacao.ClassificacaoServico;
import br.com.gestaofutebol.calendario.dominio.Chaveamento;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.Placar;
import br.com.gestaofutebol.calendario.dominio.SituacaoPartida;
import br.com.gestaofutebol.clube.adaptadores.web.TimeResposta;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Chaves de uma competição de mata-mata, por fase. */
public record ChavesResposta(UUID competicaoId, UUID timeDoClubeId, List<FaseResposta> fases) {

    public record FaseResposta(
            int numero,

            @Schema(
                    types = {"string", "null"},
                    description = "Ex.: Quartas de final")
            String descricao,

            List<ConfrontoResposta> confrontos) {}

    public record ConfrontoResposta(
            TimeResposta timeA,
            TimeResposta timeB,

            @Schema(description = "Gols de A nos jogos encerrados")
            int golsA,

            int golsB,
            boolean encerrado,

            @Schema(
                    types = {"string", "null"},
                    format = "uuid",
                    description = "Nulo se não terminou ou se o agregado empatou")
            UUID vencedorId,

            List<JogoDaChaveResposta> jogos) {}

    public record JogoDaChaveResposta(
            UUID id,
            Instant dataHora,
            UUID mandanteId,
            SituacaoPartida situacao,
            @Schema(types = {"integer", "null"}) Integer golsMandante,
            @Schema(types = {"integer", "null"}) Integer golsVisitante) {

        static JogoDaChaveResposta de(Partida p) {
            return new JogoDaChaveResposta(
                    p.id(),
                    p.dataHora(),
                    p.mandanteId(),
                    p.situacao(),
                    p.placarOpcional().map(Placar::golsMandante).orElse(null),
                    p.placarOpcional().map(Placar::golsVisitante).orElse(null));
        }
    }

    static ChavesResposta de(ClassificacaoServico.Chaves c) {
        return new ChavesResposta(
                c.competicao().id(),
                c.timeDoClube(),
                c.fases().stream()
                        .map(f -> new FaseResposta(
                                f.rodada().numero(),
                                f.rodada().descricao(),
                                f.confrontos().stream()
                                        .map(x -> confronto(x, c))
                                        .toList()))
                        .toList());
    }

    private static ConfrontoResposta confronto(Chaveamento.Confronto x, ClassificacaoServico.Chaves c) {
        return new ConfrontoResposta(
                TimeResposta.de(c.times().get(x.timeA())),
                TimeResposta.de(c.times().get(x.timeB())),
                x.golsA(),
                x.golsB(),
                x.encerrado(),
                x.vencedor().orElse(null),
                x.partidas().stream().map(JogoDaChaveResposta::de).toList());
    }
}
