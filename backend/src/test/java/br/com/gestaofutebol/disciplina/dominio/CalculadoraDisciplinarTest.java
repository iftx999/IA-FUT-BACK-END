package br.com.gestaofutebol.disciplina.dominio;

import static br.com.gestaofutebol.disciplina.dominio.EstadoDisciplinar.PENDURADO;
import static br.com.gestaofutebol.disciplina.dominio.EstadoDisciplinar.REGULAR;
import static br.com.gestaofutebol.disciplina.dominio.EstadoDisciplinar.SUSPENSO;
import static org.assertj.core.api.Assertions.assertThat;

import br.com.gestaofutebol.calendario.dominio.RegulamentoDisciplinar;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CalculadoraDisciplinarTest {

    private static final UUID ATLETA = UUID.randomUUID();
    private static final RegulamentoDisciplinar PADRAO = RegulamentoDisciplinar.PADRAO;

    private final CalculadoraDisciplinar calculadora = new CalculadoraDisciplinar();

    /** Jogos 1..n; os {@code encerrados} primeiros estão encerrados, os demais ainda por jogar. */
    private static List<JogoDoClube> jogos(int n, int encerrados) {
        return IntStream.rangeClosed(1, n)
                .mapToObj(i -> new JogoDoClube(UUID.nameUUIDFromBytes(("j" + i).getBytes()), i, i <= encerrados))
                .toList();
    }

    private static Cartao cartao(JogoDoClube jogo, TipoCartao tipo) {
        return new Cartao(
                UUID.randomUUID(),
                UUID.randomUUID(),
                jogo.partidaId(),
                UUID.randomUUID(),
                ATLETA,
                tipo,
                30,
                Instant.EPOCH);
    }

    /** Um amarelo em cada um dos jogos informados (1-based). */
    private static List<Cartao> amarelosNos(List<JogoDoClube> jogos, int... numeros) {
        List<Cartao> lista = new ArrayList<>();
        for (int n : numeros) {
            lista.add(cartao(jogos.get(n - 1), TipoCartao.AMARELO));
        }
        return lista;
    }

    @ParameterizedTest(name = "{0} amarelo(s) com limite 3 -> {1}")
    @CsvSource({"0, REGULAR, 0", "1, REGULAR, 1", "2, PENDURADO, 2", "3, SUSPENSO, 0"})
    void acumuloDeAmarelos(int quantidade, EstadoDisciplinar esperado, int acumulados) {
        List<JogoDoClube> js = jogos(4, 3);
        int[] numeros = IntStream.rangeClosed(1, quantidade).toArray();

        SituacaoDisciplinar s = calculadora.calcular(PADRAO, js, amarelosNos(js, numeros));

        assertThat(s.estado()).isEqualTo(esperado);
        assertThat(s.amarelosAcumulados()).isEqualTo(acumulados);
        assertThat(s.jogosDeSuspensao()).isEqualTo(esperado == SUSPENSO ? 1 : 0);
    }

    @Test
    void vermelhoDiretoGeraASuspensaoDoRegulamento() {
        List<JogoDoClube> js = jogos(3, 1);
        List<Cartao> vermelho = List.of(cartao(js.get(0), TipoCartao.VERMELHO));

        assertThat(calculadora.calcular(PADRAO, js, vermelho)).isEqualTo(new SituacaoDisciplinar(0, 1, SUSPENSO));
        assertThat(calculadora
                        .calcular(new RegulamentoDisciplinar(3, 2, null), js, vermelho)
                        .jogosDeSuspensao())
                .isEqualTo(2);
        assertThat(calculadora
                        .calcular(new RegulamentoDisciplinar(3, 0, null), js, vermelho)
                        .estado())
                .isEqualTo(REGULAR);
    }

    @Test
    void doisAmarelosNaMesmaPartidaViramExpulsaoENaoEntramNoAcumulo() {
        List<JogoDoClube> js = jogos(3, 1);
        List<Cartao> cartoes = List.of(cartao(js.get(0), TipoCartao.AMARELO), cartao(js.get(0), TipoCartao.AMARELO));

        assertThat(calculadora.calcular(PADRAO, js, cartoes)).isEqualTo(new SituacaoDisciplinar(0, 1, SUSPENSO));
    }

    @Test
    void amareloSeguidoDeVermelhoDiretoContaNoAcumulo() {
        List<JogoDoClube> js = jogos(3, 2);
        List<Cartao> cartoes = new ArrayList<>(amarelosNos(js, 1));
        cartoes.add(cartao(js.get(1), TipoCartao.AMARELO));
        cartoes.add(cartao(js.get(1), TipoCartao.VERMELHO));

        // Jogo 1: 1 amarelo. Jogo 2: amarelo (2º acumulado) + vermelho direto.
        assertThat(calculadora.calcular(PADRAO, js, cartoes)).isEqualTo(new SituacaoDisciplinar(2, 1, SUSPENSO));
    }

    @Test
    void suspensaoEhCumpridaNoJogoSeguinteEncerradoEAContagemRecomeca() {
        List<JogoDoClube> ateJogo4 = jogos(5, 4);
        // Amarelos nos jogos 1, 2 e 3: suspenso para o 4; o 4 encerrado cumpre.
        SituacaoDisciplinar depois = calculadora.calcular(PADRAO, ateJogo4, amarelosNos(ateJogo4, 1, 2, 3));
        assertThat(depois).isEqualTo(new SituacaoDisciplinar(0, 0, REGULAR));

        List<JogoDoClube> jogo4Agendado = jogos(5, 3);
        assertThat(calculadora
                        .calcular(PADRAO, jogo4Agendado, amarelosNos(jogo4Agendado, 1, 2, 3))
                        .estado())
                .isEqualTo(SUSPENSO);
    }

    @Test
    void doisJogosDeSuspensaoPrecisamDeDoisJogosEncerrados() {
        RegulamentoDisciplinar doisJogos = new RegulamentoDisciplinar(3, 2, null);
        List<JogoDoClube> js = jogos(4, 2);
        List<Cartao> vermelho = List.of(cartao(js.get(0), TipoCartao.VERMELHO));

        assertThat(calculadora.calcular(doisJogos, js, vermelho).jogosDeSuspensao())
                .isEqualTo(1);
        assertThat(calculadora.calcular(doisJogos, jogos(4, 3), vermelho).estado())
                .isEqualTo(REGULAR);
    }

    @Test
    void parametrosDiferentesMudamOResultado() {
        List<JogoDoClube> js = jogos(4, 3);
        List<Cartao> tres = amarelosNos(js, 1, 2, 3);

        assertThat(calculadora
                        .calcular(new RegulamentoDisciplinar(4, 1, null), js, tres)
                        .estado())
                .isEqualTo(PENDURADO);
        assertThat(calculadora
                        .calcular(new RegulamentoDisciplinar(5, 1, null), js, tres)
                        .estado())
                .isEqualTo(REGULAR);
        assertThat(calculadora
                        .calcular(new RegulamentoDisciplinar(2, 1, null), js, amarelosNos(js, 1))
                        .estado())
                .isEqualTo(PENDURADO);
        // Limite 1: nunca pendurado; o primeiro amarelo já suspende.
        assertThat(calculadora
                        .calcular(new RegulamentoDisciplinar(1, 1, null), js, List.of())
                        .estado())
                .isEqualTo(REGULAR);
    }

    @Test
    void amarelosZeramNaRodadaDefinidaPeloRegulamento() {
        List<JogoDoClube> js = jogos(5, 4);
        List<Cartao> doisAntesDaFase = amarelosNos(js, 1, 2);

        assertThat(calculadora.calcular(PADRAO, js, doisAntesDaFase).estado()).isEqualTo(PENDURADO);
        assertThat(calculadora.calcular(new RegulamentoDisciplinar(3, 1, 3), js, doisAntesDaFase))
                .isEqualTo(new SituacaoDisciplinar(0, 0, REGULAR));
        // Amarelo na própria rodada de virada já conta na nova fase.
        assertThat(calculadora.calcular(new RegulamentoDisciplinar(3, 1, 3), js, amarelosNos(js, 1, 2, 3)))
                .isEqualTo(new SituacaoDisciplinar(1, 0, REGULAR));
    }

    @Test
    void cartaoDeJogoForaDaCompeticaoNaoConta() {
        List<JogoDoClube> js = jogos(2, 1);
        Cartao deOutroJogo = cartao(new JogoDoClube(UUID.randomUUID(), 1, true), TipoCartao.VERMELHO);
        assertThat(calculadora.calcular(PADRAO, js, List.of(deOutroJogo))).isEqualTo(SituacaoDisciplinar.REGULAR);
    }
}
