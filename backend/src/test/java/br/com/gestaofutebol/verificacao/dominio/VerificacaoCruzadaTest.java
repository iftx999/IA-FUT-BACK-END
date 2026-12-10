package br.com.gestaofutebol.verificacao.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.gestaofutebol.ingestao.dominio.TipoDeFonte;
import br.com.gestaofutebol.verificacao.dominio.VerificacaoCruzada.Avaliacao;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class VerificacaoCruzadaTest {

    private static final Instant T0 = Instant.parse("2026-12-01T12:00:00Z");
    private static final String DISPONIBILIDADE = "disponibilidade:atleta:1";
    private static final String PLACAR = "partida:1";
    private static final String ESCALACAO = "escalacao:time:1";
    private static final String FORA = "INDISPONIVEL:LESAO";
    private static final String DISPONIVEL = AssuntoDoFato.DISPONIVEL;

    private final VerificacaoCruzada regra = new VerificacaoCruzada(Duration.ofDays(7), new BigDecimal("0.80"));

    /** Afirmação de teste: fonte e domínio pelo nome; trecho e título opcionais. */
    private static Afirmacao a(String fonte, TipoDeFonte tipo, String dominio, String sentido) {
        return a(fonte, tipo, dominio, sentido, null, false, true, T0, "0.40");
    }

    private static Afirmacao a(
            String fonte,
            TipoDeFonte tipo,
            String dominio,
            String sentido,
            String trecho,
            boolean especulado,
            boolean ativa,
            Instant quando,
            String peso) {
        return new Afirmacao(
                UUID.randomUUID(),
                UUID.nameUUIDFromBytes(fonte.getBytes()),
                tipo,
                ativa,
                new BigDecimal(peso),
                dominio,
                trecho,
                null,
                sentido,
                especulado,
                quando);
    }

    private static final TipoDeFonte IMPRENSA = TipoDeFonte.IMPRENSA;
    private static final TipoDeFonte OFICIAL = TipoDeFonte.OFICIAL;

    record Caso(
            String nome,
            String assunto,
            List<Afirmacao> fatos,
            List<NivelDeConfianca> confiancas,
            List<SituacaoDoFato> situacoes) {
        @Override
        public String toString() {
            return nome;
        }
    }

    static Stream<Arguments> casos() {
        return Stream.of(
                        new Caso(
                                "uma fonte não oficial é RUMOR",
                                DISPONIBILIDADE,
                                List.of(a("A", IMPRENSA, "a.com", FORA)),
                                List.of(NivelDeConfianca.RUMOR),
                                List.of(SituacaoDoFato.VIGENTE)),
                        new Caso(
                                "fonte oficial é OFICIAL",
                                DISPONIBILIDADE,
                                List.of(a("Clube", OFICIAL, "clube.com.br", FORA)),
                                List.of(NivelDeConfianca.OFICIAL),
                                List.of(SituacaoDoFato.VIGENTE)),
                        new Caso(
                                "duas fontes independentes concordando confirmam",
                                DISPONIBILIDADE,
                                List.of(a("A", IMPRENSA, "a.com", FORA), a("B", IMPRENSA, "b.com", FORA)),
                                List.of(NivelDeConfianca.CONFIRMADO_POR_VARIAS, NivelDeConfianca.CONFIRMADO_POR_VARIAS),
                                List.of(SituacaoDoFato.VIGENTE, SituacaoDoFato.VIGENTE)),
                        new Caso(
                                "duas fontes do catálogo no mesmo domínio contam como uma",
                                DISPONIBILIDADE,
                                List.of(a("A", IMPRENSA, "a.com", FORA), a("A2", IMPRENSA, "a.com", FORA)),
                                List.of(NivelDeConfianca.RUMOR, NivelDeConfianca.RUMOR),
                                List.of(SituacaoDoFato.VIGENTE, SituacaoDoFato.VIGENTE)),
                        new Caso(
                                "a mesma notícia republicada por outro site não conta duas vezes",
                                DISPONIBILIDADE,
                                List.of(
                                        a("A", IMPRENSA, "a.com", FORA, "diego sente a coxa", false, true, T0, "0.40"),
                                        a("B", IMPRENSA, "b.com", FORA, "diego sente a coxa", false, true, T0, "0.40")),
                                List.of(NivelDeConfianca.RUMOR, NivelDeConfianca.RUMOR),
                                List.of(SituacaoDoFato.VIGENTE, SituacaoDoFato.VIGENTE)),
                        new Caso(
                                "duas independentes sem peso suficiente seguem RUMOR",
                                DISPONIBILIDADE,
                                List.of(
                                        a("A", IMPRENSA, "a.com", FORA, null, false, true, T0, "0.30"),
                                        a("B", IMPRENSA, "b.com", FORA, null, false, true, T0, "0.30")),
                                List.of(NivelDeConfianca.RUMOR, NivelDeConfianca.RUMOR),
                                List.of(SituacaoDoFato.VIGENTE, SituacaoDoFato.VIGENTE)),
                        new Caso(
                                "especulado não confirma nem é confirmado",
                                DISPONIBILIDADE,
                                List.of(
                                        a("A", IMPRENSA, "a.com", FORA),
                                        a("B", IMPRENSA, "b.com", FORA, null, true, true, T0, "0.40")),
                                List.of(NivelDeConfianca.RUMOR, NivelDeConfianca.RUMOR),
                                List.of(SituacaoDoFato.VIGENTE, SituacaoDoFato.VIGENTE)),
                        new Caso(
                                "especulado de fonte oficial é RUMOR",
                                DISPONIBILIDADE,
                                List.of(a("Clube", OFICIAL, "clube.com.br", FORA, null, true, true, T0, "0.95")),
                                List.of(NivelDeConfianca.RUMOR),
                                List.of(SituacaoDoFato.VIGENTE)),
                        new Caso(
                                "imprensa contra imprensa: conflito dos dois lados",
                                DISPONIBILIDADE,
                                List.of(a("A", IMPRENSA, "a.com", FORA), a("B", IMPRENSA, "b.com", DISPONIVEL)),
                                List.of(NivelDeConfianca.RUMOR, NivelDeConfianca.RUMOR),
                                List.of(SituacaoDoFato.EM_CONFLITO, SituacaoDoFato.EM_CONFLITO)),
                        new Caso(
                                "oficial contra imprensa: a oficial vale e a imprensa fica contestada",
                                DISPONIBILIDADE,
                                List.of(
                                        a("Clube", OFICIAL, "clube.com.br", DISPONIVEL),
                                        a("A", IMPRENSA, "a.com", FORA)),
                                List.of(NivelDeConfianca.OFICIAL, NivelDeConfianca.RUMOR),
                                List.of(SituacaoDoFato.VIGENTE, SituacaoDoFato.CONTESTADO)),
                        new Caso(
                                "lesão e suspensão não se opõem (as duas dizem indisponível)",
                                DISPONIBILIDADE,
                                List.of(
                                        a("A", IMPRENSA, "a.com", FORA),
                                        a("B", IMPRENSA, "b.com", "INDISPONIVEL:SUSPENSAO")),
                                List.of(NivelDeConfianca.RUMOR, NivelDeConfianca.RUMOR),
                                List.of(SituacaoDoFato.VIGENTE, SituacaoDoFato.VIGENTE)),
                        new Caso(
                                "placares diferentes de duas APIs: conflito",
                                PLACAR,
                                List.of(
                                        a("API 1", TipoDeFonte.API_ESPORTIVA, "api1.com", "2 x 1"),
                                        a("API 2", TipoDeFonte.API_ESPORTIVA, "api2.com", "2 x 2")),
                                List.of(NivelDeConfianca.RUMOR, NivelDeConfianca.RUMOR),
                                List.of(SituacaoDoFato.EM_CONFLITO, SituacaoDoFato.EM_CONFLITO)),
                        new Caso(
                                "escalações diferentes não se opõem nem se confirmam",
                                ESCALACAO,
                                List.of(a("A", IMPRENSA, "a.com", "4 3 3"), a("B", IMPRENSA, "b.com", "3 5 2")),
                                List.of(NivelDeConfianca.RUMOR, NivelDeConfianca.RUMOR),
                                List.of(SituacaoDoFato.VIGENTE, SituacaoDoFato.VIGENTE)),
                        new Caso(
                                "fonte desativada não confirma os outros",
                                DISPONIBILIDADE,
                                List.of(
                                        a("A", IMPRENSA, "a.com", FORA),
                                        a("B", IMPRENSA, "b.com", FORA, null, false, false, T0, "0.40")),
                                List.of(NivelDeConfianca.RUMOR, NivelDeConfianca.RUMOR),
                                List.of(SituacaoDoFato.VIGENTE, SituacaoDoFato.VIGENTE)))
                .map(Arguments::of);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("casos")
    void tabela_de_casos(Caso caso) {
        Map<UUID, Avaliacao> r = regra.avaliar(caso.assunto(), caso.fatos());

        assertThat(caso.fatos().stream().map(f -> r.get(f.fatoId()).confianca()))
                .as("confiança")
                .containsExactlyElementsOf(caso.confiancas());
        assertThat(caso.fatos().stream().map(f -> r.get(f.fatoId()).situacao()))
                .as("situação")
                .containsExactlyElementsOf(caso.situacoes());
    }

    @Test
    void mudanca_no_tempo_substitui_o_fato_antigo_e_mantem_o_novo() {
        var antiga = a("A", IMPRENSA, "a.com", FORA, null, false, true, T0, "0.40");
        var nova = a("B", IMPRENSA, "b.com", DISPONIVEL, null, false, true, T0.plus(Duration.ofDays(8)), "0.40");

        Map<UUID, Avaliacao> r = regra.avaliar(DISPONIBILIDADE, List.of(antiga, nova));

        assertThat(r.get(antiga.fatoId()).situacao()).isEqualTo(SituacaoDoFato.SUBSTITUIDO);
        assertThat(r.get(antiga.fatoId()).substituidoPor()).isEqualTo(nova.fatoId());
        assertThat(r.get(nova.fatoId()).situacao()).isEqualTo(SituacaoDoFato.VIGENTE);
    }

    @Test
    void da_mesma_fonte_vale_so_o_mais_recente_mesmo_dentro_da_janela() {
        var lesao = a("A", IMPRENSA, "a.com", FORA, null, false, true, T0, "0.40");
        var retorno = a("A", IMPRENSA, "a.com", DISPONIVEL, null, false, true, T0.plusSeconds(3600), "0.40");

        Map<UUID, Avaliacao> r = regra.avaliar(DISPONIBILIDADE, List.of(lesao, retorno));

        assertThat(r.get(lesao.fatoId()).situacao()).isEqualTo(SituacaoDoFato.SUBSTITUIDO);
        assertThat(r.get(lesao.fatoId()).substituidoPor()).isEqualTo(retorno.fatoId());
        assertThat(r.get(retorno.fatoId()).situacao())
                .as("não há conflito consigo mesma")
                .isEqualTo(SituacaoDoFato.VIGENTE);
    }

    @Test
    void placar_nao_envelhece() {
        var antigo = a("API 1", TipoDeFonte.API_ESPORTIVA, "api1.com", "2 x 1", null, false, true, T0, "0.90");
        var novo = a(
                "API 2",
                TipoDeFonte.API_ESPORTIVA,
                "api2.com",
                "2 x 1",
                null,
                false,
                true,
                T0.plus(Duration.ofDays(30)),
                "0.90");

        Map<UUID, Avaliacao> r = regra.avaliar(PLACAR, List.of(antigo, novo));

        assertThat(r.values()).allSatisfy(av -> {
            assertThat(av.situacao()).isEqualTo(SituacaoDoFato.VIGENTE);
            assertThat(av.confianca()).isEqualTo(NivelDeConfianca.CONFIRMADO_POR_VARIAS);
            assertThat(av.fontesIndependentes()).isEqualTo(2);
        });
    }

    @Test
    void republicacao_e_transitiva_e_o_peso_de_cada_origem_e_o_maior() {
        // A e B republicam o mesmo trecho; B e C estão no mesmo domínio: A, B e C são uma origem só.
        var fa = a("A", IMPRENSA, "a.com", FORA, "mesmo trecho", false, true, T0, "0.40");
        var fb = a("B", IMPRENSA, "b.com", FORA, "mesmo trecho", false, true, T0, "0.40");
        var fc = a("C", IMPRENSA, "b.com", FORA, null, false, true, T0, "0.90");
        var fd = a("D", IMPRENSA, "d.com", FORA, null, false, true, T0, "0.10");

        Map<UUID, Avaliacao> r = regra.avaliar(DISPONIBILIDADE, List.of(fa, fb, fc, fd));

        assertThat(VerificacaoCruzada.origens(List.of(fa, fb, fc, fd))).hasSize(2);
        assertThat(r.get(fd.fatoId()).fontesIndependentes()).isEqualTo(2);
        assertThat(r.get(fd.fatoId()).confianca())
                .as("0,90 + 0,10 chega a 0,80")
                .isEqualTo(NivelDeConfianca.CONFIRMADO_POR_VARIAS);
    }

    @Test
    void imprensa_que_concorda_com_a_oficial_e_confirmada() {
        var oficial = a("Clube", OFICIAL, "clube.com.br", FORA, null, false, true, T0, "0.95");
        var imprensa = a("A", IMPRENSA, "a.com", FORA);

        Map<UUID, Avaliacao> r = regra.avaliar(DISPONIBILIDADE, List.of(oficial, imprensa));

        assertThat(r.get(oficial.fatoId()).confianca()).isEqualTo(NivelDeConfianca.OFICIAL);
        assertThat(r.get(imprensa.fatoId()).confianca()).isEqualTo(NivelDeConfianca.CONFIRMADO_POR_VARIAS);
    }

    @Test
    void duas_oficiais_opostas_ficam_em_conflito() {
        var uma = a("Clube", OFICIAL, "clube.com.br", FORA, null, false, true, T0, "0.95");
        var outra = a("Federação", OFICIAL, "fed.org", DISPONIVEL, null, false, true, T0, "0.95");

        Map<UUID, Avaliacao> r = regra.avaliar(DISPONIBILIDADE, List.of(uma, outra));

        assertThat(r.values()).extracting(Avaliacao::situacao).containsOnly(SituacaoDoFato.EM_CONFLITO);
        assertThat(r.values()).extracting(Avaliacao::confianca).containsOnly(NivelDeConfianca.OFICIAL);
    }

    @Test
    void janela_precisa_ser_positiva() {
        assertThatThrownBy(() -> new VerificacaoCruzada(Duration.ZERO, BigDecimal.ONE))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
