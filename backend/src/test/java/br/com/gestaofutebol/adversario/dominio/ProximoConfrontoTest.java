package br.com.gestaofutebol.adversario.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.Placar;
import br.com.gestaofutebol.calendario.dominio.SituacaoPartida;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** T026: qual confronto o relatório automático prepara depois de uma partida encerrada. */
class ProximoConfrontoTest {

    private static final Instant AGORA = Instant.parse("2026-06-10T15:00:00Z");
    private static final UUID CLUBE = UUID.randomUUID();
    private static final UUID TIME = UUID.randomUUID();

    private final Partida encerrada = partida(AGORA.minus(Duration.ofHours(3)), SituacaoPartida.ENCERRADA);

    @Test
    void prepara_o_proximo_jogo_agendado_em_qualquer_competicao() {
        Partida proxima = partida(AGORA.plus(Duration.ofDays(3)), SituacaoPartida.AGENDADA);
        Partida depois = partida(AGORA.plus(Duration.ofDays(7)), SituacaoPartida.AGENDADA);
        Partida antiga = partida(AGORA.minus(Duration.ofDays(7)), SituacaoPartida.ENCERRADA);

        assertThat(ProximoConfronto.decidir(encerrada, List.of(depois, antiga, encerrada, proxima), AGORA))
                .isEqualTo(new ProximoConfronto.Preparar(proxima));
    }

    @Test
    void sem_proximo_jogo_aguarda() {
        assertThat(ProximoConfronto.decidir(encerrada, List.of(encerrada), AGORA))
                .isInstanceOf(ProximoConfronto.Aguardar.class);
        // Agendada com data que já passou (não atualizada) não conta como próximo jogo.
        Partida atrasada = partida(AGORA.minus(Duration.ofHours(1)), SituacaoPartida.AGENDADA);
        assertThat(ProximoConfronto.decidir(encerrada, List.of(atrasada), AGORA))
                .isInstanceOf(ProximoConfronto.Aguardar.class);
    }

    @Test
    void importacao_de_temporada_so_segue_a_ultima_encerrada() {
        Partida posterior = partida(AGORA.minus(Duration.ofHours(1)), SituacaoPartida.ENCERRADA);
        Partida proxima = partida(AGORA.plus(Duration.ofDays(3)), SituacaoPartida.AGENDADA);

        assertThat(ProximoConfronto.decidir(encerrada, List.of(posterior, proxima), AGORA))
                .isEqualTo(new ProximoConfronto.Descartar(ProximoConfronto.JOGO_POSTERIOR_ENCERRADO));
    }

    @Test
    void proximo_jogo_em_andamento_descarta() {
        Partida rolando = partida(AGORA.minus(Duration.ofMinutes(30)), SituacaoPartida.EM_ANDAMENTO);

        assertThat(ProximoConfronto.decidir(encerrada, List.of(rolando), AGORA))
                .isEqualTo(new ProximoConfronto.Descartar(ProximoConfronto.PROXIMO_JA_COMECOU));
    }

    private static Partida partida(Instant quando, SituacaoPartida situacao) {
        return new Partida(
                UUID.randomUUID(),
                CLUBE,
                UUID.randomUUID(),
                UUID.randomUUID(),
                quando,
                TIME,
                UUID.randomUUID(),
                situacao,
                situacao.admitePlacar() ? new Placar(1, 0) : null,
                situacao == SituacaoPartida.ENCERRADA,
                false);
    }
}
