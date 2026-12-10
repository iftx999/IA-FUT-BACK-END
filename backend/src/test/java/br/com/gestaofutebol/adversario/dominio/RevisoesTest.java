package br.com.gestaofutebol.adversario.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/** T026: revisões do relatório antes do jogo. */
class RevisoesTest {

    private static final List<Duration> MARCOS =
            List.of(Duration.ofHours(2), Duration.ofHours(48), Duration.ofHours(24));
    private static final Instant AGORA = Instant.parse("2026-06-10T15:00:00Z");

    @Test
    void agenda_so_os_marcos_que_ainda_vao_chegar() {
        assertThat(Revisoes.agendaveis(AGORA.plus(Duration.ofDays(5)), MARCOS, AGORA))
                .containsExactly(Duration.ofHours(48), Duration.ofHours(24), Duration.ofHours(2));
        // Jogo em 30 h: o marco de 48 h já passou; o relatório inicial cobre.
        assertThat(Revisoes.agendaveis(AGORA.plus(Duration.ofHours(30)), MARCOS, AGORA))
                .containsExactly(Duration.ofHours(24), Duration.ofHours(2));
        assertThat(Revisoes.agendaveis(AGORA.plus(Duration.ofHours(1)), MARCOS, AGORA))
                .isEmpty();
    }

    @Test
    void revisao_roda_depois_do_marco_mais_a_espera_e_tem_rotulo() {
        Instant jogo = Instant.parse("2026-06-12T22:00:00Z");
        assertThat(Revisoes.quando(jogo, Duration.ofHours(2), Duration.ofMinutes(20)))
                .isEqualTo(Instant.parse("2026-06-12T20:20:00Z"));
        assertThat(Revisoes.rotulo(Duration.ofHours(48))).isEqualTo("48 h");
        assertThat(Revisoes.rotulo(Duration.ofMinutes(90))).isEqualTo("90 min");
    }
}
