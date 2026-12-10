package br.com.gestaofutebol.fadiga.dominio;

import static br.com.gestaofutebol.fadiga.dominio.NivelDeFadiga.ALTA;
import static br.com.gestaofutebol.fadiga.dominio.NivelDeFadiga.BAIXA;
import static br.com.gestaofutebol.fadiga.dominio.NivelDeFadiga.MEDIA;
import static br.com.gestaofutebol.fadiga.dominio.NivelDeFadiga.NAO_CALCULADO;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class MotorDeFadigaTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 8);

    private static RegraDeFadiga minutos(int janela, int limite, NivelDeFadiga nivel) {
        return new RegraDeFadiga(TipoDeRegra.MINUTOS_JOGADOS, janela, BigDecimal.valueOf(limite), nivel, true);
    }

    private static RegraDeFadiga jogos(int janela, int limite, NivelDeFadiga nivel) {
        return new RegraDeFadiga(TipoDeRegra.JOGOS_NA_JANELA, janela, BigDecimal.valueOf(limite), nivel, true);
    }

    private static RegraDeFadiga intervalo(int minimo, NivelDeFadiga nivel) {
        return new RegraDeFadiga(TipoDeRegra.INTERVALO_CURTO, null, BigDecimal.valueOf(minimo), nivel, true);
    }

    private static RegraDeFadiga carga(int janela, int limite, NivelDeFadiga nivel) {
        return new RegraDeFadiga(TipoDeRegra.CARGA_DE_TREINO, janela, BigDecimal.valueOf(limite), nivel, true);
    }

    /** Histórico montado por "dias atrás": jogo(2, 90) = jogou 90 min há 2 dias. */
    private static final class Historico {
        private final List<HistoricoDoAtleta.Jogo> jogos = new ArrayList<>();
        private final List<HistoricoDoAtleta.Treino> treinos = new ArrayList<>();
        private final List<LocalDate> semEscalacao = new ArrayList<>();
        private final java.util.Set<LocalDate> cargaNoClube = new java.util.HashSet<>();

        Historico jogo(int diasAtras, int min) {
            jogos.add(new HistoricoDoAtleta.Jogo(HOJE.minusDays(diasAtras), min));
            return this;
        }

        Historico treino(int diasAtras, int carga) {
            treinos.add(new HistoricoDoAtleta.Treino(HOJE.minusDays(diasAtras), BigDecimal.valueOf(carga)));
            cargaNoClube.add(HOJE.minusDays(diasAtras));
            return this;
        }

        Historico semEscalacao(int diasAtras) {
            semEscalacao.add(HOJE.minusDays(diasAtras));
            return this;
        }

        Historico cargaDeOutro(int diasAtras) {
            cargaNoClube.add(HOJE.minusDays(diasAtras));
            return this;
        }

        HistoricoDoAtleta pronto() {
            return new HistoricoDoAtleta(HOJE, jogos, treinos, semEscalacao, Set.copyOf(cargaNoClube));
        }
    }

    private static Historico h() {
        return new Historico();
    }

    static Stream<Arguments> casos() {
        return Stream.of(
                // Minutos na janela: dispara ao chegar no limite; jogo fora da janela não conta.
                Arguments.of(
                        "minutos abaixo",
                        List.of(minutos(7, 180, MEDIA)),
                        h().jogo(2, 90).jogo(5, 89),
                        BAIXA),
                Arguments.of(
                        "minutos no limite",
                        List.of(minutos(7, 180, MEDIA)),
                        h().jogo(2, 90).jogo(5, 90),
                        MEDIA),
                Arguments.of(
                        "jogo fora da janela",
                        List.of(minutos(7, 180, MEDIA)),
                        h().jogo(2, 90).jogo(7, 90),
                        BAIXA),
                Arguments.of(
                        "jogo no último dia da janela",
                        List.of(minutos(7, 180, MEDIA)),
                        h().jogo(0, 90).jogo(6, 90),
                        MEDIA),
                // Jogos na janela: só conta jogo com minuto em campo.
                Arguments.of(
                        "3 jogos em 7 dias",
                        List.of(jogos(7, 3, ALTA)),
                        h().jogo(1, 30).jogo(3, 90).jogo(6, 10),
                        ALTA),
                Arguments.of(
                        "banco não conta",
                        List.of(jogos(7, 3, ALTA)),
                        h().jogo(1, 0).jogo(3, 90).jogo(6, 10),
                        BAIXA),
                // Intervalo: dispara quando é menor que o mínimo.
                Arguments.of("intervalo curto", List.of(intervalo(3, MEDIA)), h().jogo(2, 90), MEDIA),
                Arguments.of("intervalo igual ao mínimo", List.of(intervalo(3, MEDIA)), h().jogo(3, 90), BAIXA),
                Arguments.of("jogou hoje", List.of(intervalo(3, MEDIA)), h().jogo(0, 45), MEDIA),
                Arguments.of("sem jogo, só treino", List.of(intervalo(3, MEDIA)), h().treino(1, 300), BAIXA),
                // Carga de treino na janela.
                Arguments.of(
                        "carga acima",
                        List.of(carga(7, 2000, ALTA)),
                        h().treino(1, 1200).treino(4, 800),
                        ALTA),
                Arguments.of(
                        "carga abaixo",
                        List.of(carga(7, 2000, ALTA)),
                        h().treino(1, 1200).treino(4, 799),
                        BAIXA),
                // Combinação: vale o maior nível disparado.
                Arguments.of(
                        "média e alta → alta",
                        List.of(minutos(7, 180, MEDIA), jogos(7, 3, ALTA)),
                        h().jogo(1, 90).jogo(3, 90).jogo(5, 90),
                        ALTA),
                Arguments.of(
                        "só a média dispara",
                        List.of(minutos(7, 180, MEDIA), minutos(7, 270, ALTA)),
                        h().jogo(1, 90).jogo(4, 100),
                        MEDIA),
                // Dados insuficientes.
                Arguments.of("sem nenhum dado", List.of(minutos(7, 180, MEDIA)), h(), NAO_CALCULADO),
                Arguments.of(
                        "dado só fora do alcance", List.of(minutos(7, 180, MEDIA)), h().jogo(10, 90), NAO_CALCULADO),
                Arguments.of(
                        "partida sem escalação impede afirmar baixa",
                        List.of(minutos(7, 180, MEDIA)),
                        h().jogo(2, 90).semEscalacao(4),
                        NAO_CALCULADO),
                Arguments.of(
                        "partida sem escalação não impede o disparo",
                        List.of(minutos(7, 180, MEDIA)),
                        h().jogo(2, 90).jogo(4, 90).semEscalacao(5),
                        MEDIA),
                Arguments.of(
                        "clube sem carga lançada na janela",
                        List.of(carga(7, 2000, ALTA), minutos(7, 180, MEDIA)),
                        h().jogo(2, 60),
                        NAO_CALCULADO),
                Arguments.of(
                        "atleta sem carga, mas o clube lançou: carga zero",
                        List.of(carga(7, 2000, ALTA), minutos(7, 180, MEDIA)),
                        h().jogo(2, 60).cargaDeOutro(3),
                        BAIXA));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("casos")
    void nivelPorRegraECombinacao(
            String caso, List<RegraDeFadiga> regras, Historico historico, NivelDeFadiga esperado) {
        AvaliacaoDeFadiga a = MotorDeFadiga.avaliar(regras, historico.pronto());
        assertThat(a.nivel()).as(caso).isEqualTo(esperado);
        assertThat(a.motivos())
                .as("todo nível tem motivo")
                .isNotEmpty()
                .allSatisfy(m -> assertThat(m).isNotBlank());
    }

    @Test
    void motivoDizOIndicadorEOLimite() {
        var a = MotorDeFadiga.avaliar(
                List.of(jogos(11, 4, ALTA), minutos(7, 180, MEDIA)),
                h().jogo(1, 90).jogo(4, 90).jogo(7, 90).jogo(10, 90).pronto());
        assertThat(a.nivel()).isEqualTo(ALTA);
        // A regra média também disparou, mas o motivo mostra o que levou à alta.
        assertThat(a.motivos()).containsExactly("4 jogos em 11 dias (limite: 4)");
        assertThat(a.pendencias()).isEmpty();
    }

    @Test
    void motivoNaoRepeteOMesmoFator() {
        var a = MotorDeFadiga.avaliar(
                List.of(minutos(7, 180, ALTA), minutos(7, 270, ALTA), jogos(7, 3, ALTA), intervalo(3, MEDIA)),
                h().jogo(1, 95).jogo(3, 95).jogo(5, 95).pronto());
        assertThat(a.nivel()).isEqualTo(ALTA);
        assertThat(a.motivos())
                .containsExactly("285 min jogados em 7 dias (limite: 270)", "3 jogos em 7 dias (limite: 3)");
    }

    @Test
    void baixaMostraOsIndicadores() {
        var a = MotorDeFadiga.avaliar(
                List.of(minutos(7, 180, MEDIA), intervalo(3, MEDIA), carga(7, 3000, ALTA)),
                h().jogo(4, 1).treino(1, 1234).pronto());
        assertThat(a.nivel()).isEqualTo(BAIXA);
        assertThat(a.motivos())
                .containsExactly("Abaixo dos limites: 1 min jogados em 7 dias; intervalo de 4 dias desde o último jogo;"
                        + " carga 1.234 em 7 dias");
    }

    @Test
    void intervaloExplicaOMinimo() {
        var a = MotorDeFadiga.avaliar(
                List.of(intervalo(3, MEDIA)), h().jogo(1, 90).pronto());
        assertThat(a.motivos()).containsExactly("intervalo de 1 dia desde o último jogo (mínimo: 3 dias)");
    }

    @Test
    void naoCalculadoExplicaOQueFalta() {
        var a = MotorDeFadiga.avaliar(
                List.of(minutos(7, 180, MEDIA)),
                h().jogo(2, 90).semEscalacao(4).semEscalacao(6).pronto());
        assertThat(a.nivel()).isEqualTo(NAO_CALCULADO);
        assertThat(a.motivos()).containsExactly("2 partidas sem escalação salva nos últimos 7 dias");
    }

    @Test
    void disparoComDadoIncompletoAvisaAPendencia() {
        var a = MotorDeFadiga.avaliar(
                List.of(minutos(7, 180, MEDIA)),
                h().jogo(2, 90).jogo(4, 90).semEscalacao(5).pronto());
        assertThat(a.nivel()).isEqualTo(MEDIA);
        assertThat(a.pendencias()).containsExactly("1 partida sem escalação salva nos últimos 7 dias");
    }

    @Test
    void semRegraAtivaNaoCalcula() {
        var inativa = new RegraDeFadiga(TipoDeRegra.CARGA_DE_TREINO, 7, null, ALTA, false);
        var a = MotorDeFadiga.avaliar(List.of(inativa), h().jogo(1, 90).pronto());
        assertThat(a.nivel()).isEqualTo(NAO_CALCULADO);
        assertThat(a.motivos()).containsExactly("Nenhuma regra de fadiga ativa no clube");
    }

    @Test
    void semDadoDizOAlcance() {
        var a = MotorDeFadiga.avaliar(List.of(minutos(14, 180, MEDIA), intervalo(3, MEDIA)), h().pronto());
        assertThat(a.motivos()).containsExactly("Sem treinos nem jogos registrados nos últimos 14 dias");
    }

    @Test
    void mudarOLimiteMudaONivel() {
        HistoricoDoAtleta historico = h().jogo(1, 90).jogo(4, 90).pronto();
        assertThat(MotorDeFadiga.avaliar(List.of(minutos(7, 180, ALTA)), historico)
                        .nivel())
                .isEqualTo(ALTA);
        assertThat(MotorDeFadiga.avaliar(List.of(minutos(7, 181, ALTA)), historico)
                        .nivel())
                .isEqualTo(BAIXA);
        assertThat(MotorDeFadiga.avaliar(List.of(minutos(3, 90, MEDIA)), historico)
                        .nivel())
                .isEqualTo(MEDIA);
    }
}
