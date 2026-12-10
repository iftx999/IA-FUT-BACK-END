package br.com.gestaofutebol.calendario.adaptadores.web;

import br.com.gestaofutebol.calendario.aplicacao.ClassificacaoServico;
import br.com.gestaofutebol.calendario.dominio.Classificacao.Linha;
import br.com.gestaofutebol.calendario.dominio.Classificacao.Mando;
import br.com.gestaofutebol.calendario.dominio.Classificacao.Resultado;
import br.com.gestaofutebol.calendario.dominio.ZonaDaTabela;
import br.com.gestaofutebol.clube.adaptadores.web.TimeResposta;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;

/** Tabela de pontos corridos calculada das partidas encerradas. */
public record ClassificacaoResposta(
        UUID competicaoId,
        List<LinhaDaClassificacaoResposta> linhas,

        @Schema(description = "Critérios de desempate aplicados, em ordem, depois dos pontos")
        List<CriterioResposta> criterios,

        List<ZonaResposta> zonas,
        UUID timeDoClubeId,

        @Schema(
                types = {"string", "null"},
                format = "uuid",
                description = "Nulo sem jogo marcado na competição")
        UUID proximoAdversarioId,

        @Schema(
                types = {"string", "null"},
                format = "uuid",
                description = "O jogo contra o próximo adversário (leva ao relatório dele); nulo sem jogo marcado")
        UUID proximaPartidaId,

        @Schema(description = "Rodadas com algum jogo encerrado (para o filtro por rodada)")
        List<Integer> rodadas,

        Mando mando,

        @Schema(
                types = {"integer", "null"},
                description = "Nulo quando a tabela considera todas as rodadas")
        Integer ateRodada) {

    public record LinhaDaClassificacaoResposta(
            int posicao,
            TimeResposta time,
            int pontos,
            int jogos,
            int vitorias,
            int empates,
            int derrotas,
            int golsPro,
            int golsContra,
            int saldo,

            @Schema(description = "Até cinco resultados, do mais recente para o mais antigo")
            List<Resultado> ultimos) {

        static LinhaDaClassificacaoResposta de(ClassificacaoServico.LinhaComTime lt) {
            Linha l = lt.linha();
            return new LinhaDaClassificacaoResposta(
                    l.posicao(),
                    TimeResposta.de(lt.time()),
                    l.pontos(),
                    l.jogos(),
                    l.vitorias(),
                    l.empates(),
                    l.derrotas(),
                    l.golsPro(),
                    l.golsContra(),
                    l.saldo(),
                    l.ultimos());
        }
    }

    static ClassificacaoResposta de(ClassificacaoServico.Tabela t) {
        return new ClassificacaoResposta(
                t.competicao().id(),
                t.linhas().stream().map(LinhaDaClassificacaoResposta::de).toList(),
                t.regras().criterios().stream().map(CriterioResposta::de).toList(),
                t.regras().zonas().stream().map(ZonaResposta::de).toList(),
                t.timeDoClube(),
                t.proximoAdversario().orElse(null),
                t.proximaPartida().orElse(null),
                t.rodadas(),
                t.mando(),
                t.ateRodada().orElse(null));
    }

    static List<ZonaResposta> zonas(List<ZonaDaTabela> zonas) {
        return zonas.stream().map(ZonaResposta::de).toList();
    }
}
