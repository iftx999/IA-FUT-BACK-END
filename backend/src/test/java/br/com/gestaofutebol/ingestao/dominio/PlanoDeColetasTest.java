package br.com.gestaofutebol.ingestao.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PlanoDeColetasTest {

    private static final Instant JOGO = Instant.parse("2026-12-10T22:00:00Z");
    private static final PartidaParaColeta PARTIDA =
            new PartidaParaColeta(UUID.randomUUID(), JOGO, UUID.randomUUID(), "Adversário", true);

    private static FonteDados fonte(boolean ativa, long... horas) {
        List<Duration> antecedencias =
                java.util.Arrays.stream(horas).mapToObj(Duration::ofHours).toList();
        return new FonteDados(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "Fonte",
                TipoDeFonte.OFICIAL,
                null,
                "teste",
                BigDecimal.ONE,
                ModoDeUso.ALIMENTA_RELATORIO,
                ativa,
                antecedencias);
    }

    @Test
    void antesDaPrimeiraJanelaNadaEDevido() {
        assertThat(PlanoDeColetas.devidas(fonte(true, 48, 24, 2), List.of(PARTIDA), JOGO.minus(Duration.ofHours(49))))
                .isEmpty();
    }

    @Test
    void naJanelaDe48hColeta48h() {
        var devidas =
                PlanoDeColetas.devidas(fonte(true, 48, 24, 2), List.of(PARTIDA), JOGO.minus(Duration.ofHours(47)));
        assertThat(devidas).extracting(JanelaDeColeta::antecedencia).containsExactly(Duration.ofHours(48));
    }

    @Test
    void sistemaParadoPulaAJanelaPerdidaEFicaComAMaisPertoDoJogo() {
        var devidas = PlanoDeColetas.devidas(fonte(true, 48, 24, 2), List.of(PARTIDA), JOGO.minus(Duration.ofHours(3)));
        assertThat(devidas).extracting(JanelaDeColeta::antecedencia).containsExactly(Duration.ofHours(24));
    }

    @Test
    void jogoIniciadoNaoEColetado() {
        assertThat(PlanoDeColetas.devidas(fonte(true, 48, 24, 2), List.of(PARTIDA), JOGO))
                .isEmpty();
    }

    @Test
    void fonteInativaNaoColeta() {
        assertThat(PlanoDeColetas.devidas(fonte(false, 48), List.of(PARTIDA), JOGO.minus(Duration.ofHours(1))))
                .isEmpty();
    }

    @Test
    void ordemDasAntecedenciasNaoImporta() {
        var devidas = PlanoDeColetas.devidas(fonte(true, 2, 48, 24), List.of(PARTIDA), JOGO.minus(Duration.ofHours(1)));
        assertThat(devidas).extracting(JanelaDeColeta::antecedencia).containsExactly(Duration.ofHours(2));
    }

    @Test
    void proximaColetaEAJanelaFuturaMaisCedo() {
        var outra =
                new PartidaParaColeta(UUID.randomUUID(), JOGO.plus(Duration.ofDays(1)), UUID.randomUUID(), "B", false);
        var proxima = PlanoDeColetas.proxima(
                fonte(true, 48, 24, 2), List.of(outra, PARTIDA), JOGO.minus(Duration.ofHours(30)));
        assertThat(proxima).map(JanelaDeColeta::momento).contains(JOGO.minus(Duration.ofHours(24)));
    }

    @Test
    void proximaColetaPodeSerDeOutroJogoQuandoAsDoPrimeiroJaPassaram() {
        var outra =
                new PartidaParaColeta(UUID.randomUUID(), JOGO.plus(Duration.ofDays(3)), UUID.randomUUID(), "B", false);
        var proxima =
                PlanoDeColetas.proxima(fonte(true, 48, 2), List.of(PARTIDA, outra), JOGO.minus(Duration.ofHours(1)));
        assertThat(proxima).map(j -> j.partida().id()).contains(outra.id());
        assertThat(proxima).map(JanelaDeColeta::antecedencia).contains(Duration.ofHours(48));
    }

    @Test
    void fontePausadaOuSemJogoNaoTemProximaColeta() {
        assertThat(PlanoDeColetas.proxima(fonte(false, 48), List.of(PARTIDA), JOGO.minus(Duration.ofDays(5))))
                .isEmpty();
        assertThat(PlanoDeColetas.proxima(fonte(true, 48), List.of(), JOGO)).isEmpty();
        assertThat(PlanoDeColetas.proxima(fonte(true, 48), List.of(PARTIDA), JOGO))
                .isEmpty();
    }

    @Test
    void depoisDoInicioSoValemAsJanelasDepoisDoJogo() {
        var fonte = fonte(true, 24, 2, -3, -24);
        // 1 h depois do início: nenhuma janela de depois venceu, e as de antes não valem mais.
        assertThat(PlanoDeColetas.devidas(fonte, List.of(PARTIDA), JOGO.plus(Duration.ofHours(1))))
                .isEmpty();
        // 5 h depois: a de 3 h depois.
        assertThat(PlanoDeColetas.devidas(fonte, List.of(PARTIDA), JOGO.plus(Duration.ofHours(5))))
                .extracting(JanelaDeColeta::antecedencia)
                .containsExactly(Duration.ofHours(-3));
        // Dois dias depois, com o sistema parado: só a mais recente.
        assertThat(PlanoDeColetas.devidas(fonte, List.of(PARTIDA), JOGO.plus(Duration.ofDays(2))))
                .extracting(JanelaDeColeta::antecedencia)
                .containsExactly(Duration.ofHours(-24));
    }

    @Test
    void partidaAdiadaNaoTemColetaDepoisEEncerradaAntesDoHorarioNaoTemColetaAntes() {
        var fonte = fonte(true, 24, -3);
        var adiada = new PartidaParaColeta(PARTIDA.id(), JOGO, PARTIDA.adversarioId(), "Adversário", true, false, true);
        assertThat(PlanoDeColetas.devidas(fonte, List.of(adiada), JOGO.plus(Duration.ofHours(5))))
                .isEmpty();
        assertThat(PlanoDeColetas.proxima(fonte, List.of(adiada), JOGO)).isEmpty();
        var naoAgendada =
                new PartidaParaColeta(PARTIDA.id(), JOGO, PARTIDA.adversarioId(), "Adversário", true, false, false);
        assertThat(PlanoDeColetas.devidas(fonte, List.of(naoAgendada), JOGO.minus(Duration.ofHours(5))))
                .isEmpty();
        // Mas a coleta do resultado ainda vem.
        assertThat(PlanoDeColetas.proxima(fonte, List.of(naoAgendada), JOGO.minus(Duration.ofHours(5))))
                .map(JanelaDeColeta::momento)
                .contains(JOGO.plus(Duration.ofHours(3)));
    }

    @Test
    void descreveAJanela() {
        assertThat(JanelaDeColeta.descrever(Duration.ofHours(2))).isEqualTo("2 h antes do jogo");
        assertThat(JanelaDeColeta.descrever(Duration.ofMinutes(30))).isEqualTo("30 min antes do jogo");
        assertThat(JanelaDeColeta.descrever(Duration.ofHours(-3))).isEqualTo("3 h depois do início");
    }
}
