package br.com.gestaofutebol.calendario.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.gestaofutebol.calendario.dominio.CenarioDaTabela.Meta;
import br.com.gestaofutebol.calendario.dominio.Classificacao.Jogo;
import br.com.gestaofutebol.calendario.dominio.Classificacao.Pontuacao;
import br.com.gestaofutebol.calendario.dominio.Classificacao.Resultado;
import br.com.gestaofutebol.calendario.dominio.FaixaDePosicoes.Situacao;
import br.com.gestaofutebol.calendario.dominio.SimulacaoDaTabela.JogoRestante;
import br.com.gestaofutebol.ia.dominio.ExplicacaoRedigida;
import br.com.gestaofutebol.ia.dominio.ExplicacaoRedigida.Paragrafo;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Metas, próximos jogos, frases e validação da explicação (T033). */
class CenarioDaTabelaTest {

    private static final Pontuacao PONTOS = new Pontuacao(3, 1);
    private static final UUID A = UUID.randomUUID();
    private static final UUID B = UUID.randomUUID();
    private static final UUID C = UUID.randomUUID();
    private static final List<ZonaDaTabela> ZONAS = List.of(
            new ZonaDaTabela(1, 1, "Acesso", CorDaZona.PRINCIPAL),
            new ZonaDaTabela(3, 3, "Rebaixamento", CorDaZona.PERIGO));

    /** A 3 pontos, B 3, C 0 · faltam A x B e C x A. */
    private static CenarioDaTabela cenario() {
        SimulacaoDaTabela s = new SimulacaoDaTabela(
                A,
                List.of(A, B, C),
                List.of(jogo(A, C), jogo(B, C)),
                List.of(falta(A, B), falta(C, A)),
                PONTOS,
                List.of(CriterioDeDesempate.VITORIAS),
                1_000);
        return CenarioDaTabela.montar(s, ZONAS, 3, PONTOS);
    }

    private static Jogo jogo(UUID m, UUID v) {
        return new Jogo(UUID.randomUUID(), 1, Instant.EPOCH, m, v, 1, 0);
    }

    private static JogoRestante falta(UUID m, UUID v) {
        return new JogoRestante(UUID.randomUUID(), 2, Instant.EPOCH, m, v);
    }

    private static List<TextoDoCenario.Item> itens(boolean conferido) {
        return TextoDoCenario.itens(
                new TextoDoCenario.Situando("Alvorada", 1, 3, 2, 9, List.of("Bandeirantes", "Cruzeiro")),
                cenario(),
                conferido);
    }

    @Test
    void metasSaemDasZonas() {
        CenarioDaTabela c = cenario();
        assertThat(c.metas())
                .extracting(m -> m.meta().tipo(), m -> m.meta().limite(), CenarioDaTabela.MetaAvaliada::situacao)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(Meta.Tipo.ALCANCAR, 1, Situacao.POSSIVEL),
                        // Perdendo os dois, empata com C em 3 pontos e 1 vitória: pode ficar atrás.
                        org.assertj.core.groups.Tuple.tuple(Meta.Tipo.EVITAR, 2, Situacao.POSSIVEL));
        // Vencendo B, ninguém alcança 6 pontos: C chega no máximo a 3.
        assertThat(c.passos().getFirst().resultados()).containsExactly(Resultado.VITORIA);
        assertThat(c.passos().getFirst().situacoes()).containsOnly(Situacao.GARANTIDO);
        // Perdendo, B vai a 6 e A pode empatar com ele vencendo o último.
        assertThat(c.passos().get(2).situacoes()).containsExactly(Situacao.POSSIVEL, Situacao.POSSIVEL);
        assertThat(c.passos()).hasSize(5);
    }

    @Test
    void zonaForaDaTabelaOuPerigoNoTopoNaoViraMeta() {
        assertThat(Meta.de(new ZonaDaTabela(10, 12, "x", CorDaZona.PRINCIPAL), 4))
                .isEmpty();
        assertThat(Meta.de(new ZonaDaTabela(1, 4, "x", CorDaZona.PERIGO), 4)).isEmpty();
        assertThat(Meta.de(new ZonaDaTabela(3, 8, "x", CorDaZona.PRINCIPAL), 4))
                .hasValueSatisfying(m -> assertThat(m.limite()).isEqualTo(4));
    }

    @Test
    void frasesDoCalculoSemProbabilidade() {
        assertThat(itens(true))
                .extracting(TextoDoCenario.Item::id)
                .containsExactly("c1", "c2", "m1", "m2", "j1", "j2", "j3", "j4", "j5");
        assertThat(itens(true).getFirst().descricao())
                .isEqualTo("Alvorada está em 1º lugar, com 3 pontos e 2 jogos por fazer. Pode chegar a no máximo 9"
                        + " pontos.");
        assertThat(itens(true).get(4).descricao())
                .startsWith(
                        "Se vencer o próximo jogo, contra Bandeirantes: fica com 6 pontos. Posição final: 1º lugar.")
                .contains("Terminar na zona Acesso ou acima (até o 1º lugar): já garantido.");
        assertThat(itens(false).getLast().descricao()).contains("pode estar incompleto");
        assertThat(itens(false))
                .noneMatch(i -> i.descricao().contains("%")
                        || i.descricao().toLowerCase().contains("probab"));
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "O Alvorada tem 3 pontos e dois jogos por fazer. | c1 | ",
                "Vencendo o Bandeirantes, o acesso está garantido. | j1 | ",
                "Pode chegar a 12 pontos. | c1 | número",
                "Faltam quatro jogos. | c1 | número",
                "O time está garantido. | c1 | certeza",
                "O acesso tem boa probabilidade. | m1 | probabilidade",
                "Tudo certo. | z9 | não está na simulação",
                "Tudo certo. |  | sem citação"
            })
    void explicacaoSoDizOQueFoiCalculado(String texto, String citacao, String motivo) {
        var motivos = ValidacaoDaExplicacao.motivos(
                new ExplicacaoRedigida(
                        List.of(new Paragrafo(texto, citacao == null ? List.of() : List.of(citacao))), "m", "v", 1),
                itens(true));
        if (motivo == null) {
            assertThat(motivos).isEmpty();
        } else {
            assertThat(motivos).singleElement().asString().contains(motivo);
        }
    }

    @Test
    void certezaComPontosPrecisaDosPontos() {
        var itens =
                List.of(new TextoDoCenario.Item("m1", "Meta: ainda possível. Com 40 pontos ou mais, fica garantido."));
        assertThat(ValidacaoDaExplicacao.motivos(explicacao("Com 40 pontos, está garantido."), itens))
                .isEmpty();
        assertThat(ValidacaoDaExplicacao.motivos(explicacao("A vaga já está garantida."), itens))
                .hasSize(1);
        assertThat(ValidacaoDaExplicacao.motivos(new ExplicacaoRedigida(List.of(), "m", "v", 1), itens))
                .hasSize(1);
    }

    private static ExplicacaoRedigida explicacao(String texto) {
        return new ExplicacaoRedigida(List.of(new Paragrafo(texto, List.of("m1"))), "m", "v", 1);
    }
}
