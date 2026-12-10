package br.com.gestaofutebol.carga.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ResumoDeJogosTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 8);

    private static JogoDisputado jogo(int diasAtras, int minutos) {
        return new JogoDisputado(UUID.randomUUID(), HOJE.minusDays(diasAtras), minutos);
    }

    @Test
    void semJogosNaoHaIndicadores() {
        var r = ResumoDeJogos.de(List.of(), HOJE);
        assertThat(r.jogos()).isZero();
        assertThat(r.jogosEmSequencia()).isZero();
        assertThat(r.ultimoJogo()).isNull();
        assertThat(r.diasDesdeUltimoJogo()).isNull();
        assertThat(r.menorIntervaloDias()).isNull();
    }

    @Test
    void contaJogosMinutosEIntervalos() {
        var r = ResumoDeJogos.de(List.of(jogo(2, 90), jogo(5, 70), jogo(12, 90), jogo(9, 0)), HOJE);
        assertThat(r.jogos()).isEqualTo(3);
        assertThat(r.minutos()).isEqualTo(250);
        assertThat(r.ultimoJogo()).isEqualTo(HOJE.minusDays(2));
        assertThat(r.diasDesdeUltimoJogo()).isEqualTo(2);
        // Entre os jogos que ele jogou: 12 -> 5 (7 dias) e 5 -> 2 (3 dias).
        assertThat(r.menorIntervaloDias()).isEqualTo(3);
        // Jogou os dois mais recentes; no de 9 dias atrás não entrou.
        assertThat(r.jogosEmSequencia()).isEqualTo(2);
    }

    @Test
    void sequenciaZeraSeNaoJogouOUltimoJogoDoClube() {
        var r = ResumoDeJogos.de(List.of(jogo(1, 0), jogo(4, 90), jogo(7, 90)), HOJE);
        assertThat(r.jogosEmSequencia()).isZero();
        assertThat(r.jogos()).isEqualTo(2);
    }

    @Test
    void ignoraJogoDepoisDeHoje() {
        var r = ResumoDeJogos.de(List.of(jogo(-1, 90), jogo(3, 90)), HOJE);
        assertThat(r.jogos()).isEqualTo(1);
        assertThat(r.jogosEmSequencia()).isEqualTo(1);
    }

    @Test
    void doisJogosNoMesmoDiaDaoIntervaloZero() {
        var r = ResumoDeJogos.de(List.of(jogo(3, 45), jogo(3, 45)), HOJE);
        assertThat(r.menorIntervaloDias()).isZero();
    }
}
