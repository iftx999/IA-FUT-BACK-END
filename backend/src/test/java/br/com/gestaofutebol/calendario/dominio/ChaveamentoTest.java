package br.com.gestaofutebol.calendario.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ChaveamentoTest {

    private final UUID clube = UUID.randomUUID();
    private final UUID competicao = UUID.randomUUID();
    private final UUID a = UUID.randomUUID();
    private final UUID b = UUID.randomUUID();
    private final UUID c = UUID.randomUUID();
    private final UUID d = UUID.randomUUID();

    private Partida partida(Rodada r, String quando, UUID m, UUID v, Placar placar) {
        return new Partida(
                UUID.randomUUID(),
                clube,
                competicao,
                r.id(),
                Instant.parse(quando),
                m,
                v,
                placar == null ? SituacaoPartida.AGENDADA : SituacaoPartida.ENCERRADA,
                placar,
                placar != null,
                false);
    }

    @Test
    void agrupaIdaEVoltaPorFaseESomaOAgregado() {
        Rodada quartas = new Rodada(UUID.randomUUID(), clube, competicao, 1, "Quartas de final");
        Rodada semi = new Rodada(UUID.randomUUID(), clube, competicao, 2, "Semifinal");
        List<Partida> partidas = List.of(
                partida(quartas, "2026-05-01T19:00:00Z", a, b, new Placar(2, 1)),
                partida(quartas, "2026-05-02T19:00:00Z", c, d, new Placar(0, 0)),
                partida(quartas, "2026-05-08T19:00:00Z", b, a, new Placar(1, 0)),
                partida(quartas, "2026-05-09T19:00:00Z", d, c, null),
                partida(semi, "2026-05-15T19:00:00Z", a, d, null));

        List<Chaveamento.Fase> fases = Chaveamento.montar(List.of(semi, quartas), partidas);

        assertThat(fases).extracting(f -> f.rodada().descricao()).containsExactly("Quartas de final", "Semifinal");
        Chaveamento.Confronto ab = fases.getFirst().confrontos().getFirst();
        assertThat(List.of(ab.timeA(), ab.timeB())).containsExactly(a, b);
        assertThat(List.of(ab.golsA(), ab.golsB())).containsExactly(2, 2);
        assertThat(ab.partidas()).hasSize(2);
        assertThat(ab.encerrado()).isTrue();
        assertThat(ab.vencedor())
                .as("agregado empatado: pênaltis não são registrados")
                .isEmpty();
        Chaveamento.Confronto cd = fases.getFirst().confrontos().get(1);
        assertThat(cd.encerrado()).isFalse();
        assertThat(cd.vencedor()).isEmpty();
        assertThat(fases.get(1).confrontos())
                .singleElement()
                .satisfies(x -> assertThat(x.partidas()).hasSize(1));
    }

    @Test
    void vencedorPeloAgregado() {
        Rodada finalDaCopa = new Rodada(UUID.randomUUID(), clube, competicao, 3, "Final");
        Chaveamento.Confronto x = Chaveamento.montar(
                        List.of(finalDaCopa),
                        List.of(
                                partida(finalDaCopa, "2026-06-01T19:00:00Z", a, c, new Placar(1, 1)),
                                partida(finalDaCopa, "2026-06-08T19:00:00Z", c, a, new Placar(0, 2))))
                .getFirst()
                .confrontos()
                .getFirst();
        assertThat(x.vencedor()).contains(a);
    }
}
