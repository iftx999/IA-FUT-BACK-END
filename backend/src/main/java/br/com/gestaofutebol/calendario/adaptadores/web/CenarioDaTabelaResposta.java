package br.com.gestaofutebol.calendario.adaptadores.web;

import br.com.gestaofutebol.calendario.aplicacao.CenarioServico;
import br.com.gestaofutebol.calendario.dominio.CenarioDaTabela;
import br.com.gestaofutebol.calendario.dominio.Classificacao.Resultado;
import br.com.gestaofutebol.calendario.dominio.FaixaDePosicoes;
import br.com.gestaofutebol.clube.adaptadores.web.TimeResposta;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Cenário do clube na tabela (T033). Sem {@code calculo} quando há {@code motivo}. */
public record CenarioDaTabelaResposta(
        UUID competicaoId,

        @Schema(description = "Falso quando o calendário gravado não fecha um turno único nem turno e returno")
        boolean calendarioCompleto,

        int times,
        int jogosCadastrados,

        @Schema(
                types = {"string", "null"},
                description = "Por que não há cálculo")
        CenarioServico.Motivo motivo,

        @Schema(types = {"object", "null"}) CalculoDoCenarioResposta calculo) {

    public record CalculoDoCenarioResposta(
            int posicaoAtual,
            int pontos,
            int pontosMaximos,
            int jogosRestantes,
            PosicaoFinalResposta posicaoFinal,
            List<ProximoJogoDoCenarioResposta> proximos,
            List<MetaDaTabelaResposta> metas,
            List<PassoDoCenarioResposta> passos) {}

    public record PosicaoFinalResposta(
            int melhor,
            int pior,

            @Schema(description = "Falso quando a busca parou antes de provar os extremos")
            boolean exata,

            FaixaDePosicoes.Metodo metodo) {

        static PosicaoFinalResposta de(FaixaDePosicoes f) {
            return new PosicaoFinalResposta(f.melhorEncontrada(), f.piorEncontrada(), f.exata(), f.metodo());
        }
    }

    public record ProximoJogoDoCenarioResposta(
            UUID partidaId, TimeResposta adversario, boolean mandante, Instant dataHora, boolean adiado) {}

    public record MetaDaTabelaResposta(
            ZonaResposta zona,

            @Schema(description = "ALCANCAR a zona (ou acima dela) ou EVITAR a zona de perigo")
            CenarioDaTabela.Meta.Tipo tipo,

            @Schema(description = "A meta é terminar nesta posição ou melhor")
            int limite,

            FaixaDePosicoes.Situacao situacao,

            @Schema(
                    types = {"integer", "null"},
                    description = "Com menos pontos que isso, a meta é impossível")
            Integer semChanceAbaixoDe,

            @Schema(
                    types = {"integer", "null"},
                    description =
                            "Com esse total ou mais, a meta está garantida. Nulo se nem vencendo tudo há garantia")
            Integer garantemAPartirDe) {}

    public record PassoDoCenarioResposta(
            @Schema(description = "Resultados supostos nos próximos jogos do clube, em ordem")
            List<Resultado> resultados,

            int pontos,
            PosicaoFinalResposta posicaoFinal,

            @Schema(description = "Situação de cada meta, na mesma ordem de metas")
            List<FaixaDePosicoes.Situacao> situacoes) {}

    static CenarioDaTabelaResposta de(CenarioServico.Cenario c) {
        return new CenarioDaTabelaResposta(
                c.competicaoId(),
                c.calendario().completo(),
                c.calendario().times(),
                c.calendario().jogosCadastrados(),
                c.motivo().orElse(null),
                c.calculado().map(CenarioDaTabelaResposta::calculo).orElse(null));
    }

    private static CalculoDoCenarioResposta calculo(CenarioServico.Calculado c) {
        return new CalculoDoCenarioResposta(
                c.posicao(),
                c.pontos(),
                c.pontosMaximos(),
                c.jogosRestantes(),
                PosicaoFinalResposta.de(c.cenario().posicaoFinal()),
                c.proximos().stream()
                        .map(p -> new ProximoJogoDoCenarioResposta(
                                p.partidaId(), TimeResposta.de(p.adversario()), p.mandante(), p.dataHora(), p.adiado()))
                        .toList(),
                c.cenario().metas().stream()
                        .map(m -> new MetaDaTabelaResposta(
                                ZonaResposta.de(m.meta().zona()),
                                m.meta().tipo(),
                                m.meta().limite(),
                                m.situacao(),
                                m.pontos().semChanceAbaixoDe().orElse(null),
                                m.pontos().garantemAPartirDe().orElse(null)))
                        .toList(),
                c.cenario().passos().stream()
                        .map(p -> new PassoDoCenarioResposta(
                                p.resultados(), p.pontos(), PosicaoFinalResposta.de(p.posicaoFinal()), p.situacoes()))
                        .toList());
    }
}
