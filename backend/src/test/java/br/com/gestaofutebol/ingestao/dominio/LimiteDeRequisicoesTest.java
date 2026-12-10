package br.com.gestaofutebol.ingestao.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class LimiteDeRequisicoesTest {

    private static final Instant T0 = Instant.parse("2026-12-08T12:00:00Z");

    @Test
    void dentroDoLimiteNaoEspera() {
        var limite = new LimiteDeRequisicoes(2, Duration.ofMinutes(1));
        assertThat(limite.reservar(T0)).isZero();
        assertThat(limite.reservar(T0.plusSeconds(10))).isZero();
    }

    @Test
    void acimaDoLimiteEsperaAVagaAbrir() {
        var limite = new LimiteDeRequisicoes(2, Duration.ofMinutes(1));
        limite.reservar(T0);
        limite.reservar(T0.plusSeconds(10));
        assertThat(limite.reservar(T0.plusSeconds(20))).isEqualTo(Duration.ofSeconds(40));
        // A seguinte espera a vaga da segunda reserva.
        assertThat(limite.reservar(T0.plusSeconds(20))).isEqualTo(Duration.ofSeconds(50));
    }

    @Test
    void reservasAntigasSaemDaJanela() {
        var limite = new LimiteDeRequisicoes(1, Duration.ofMinutes(1));
        limite.reservar(T0);
        assertThat(limite.reservar(T0.plusSeconds(60))).isZero();
    }

    @Test
    void recusaConfiguracaoInvalida() {
        assertThatThrownBy(() -> new LimiteDeRequisicoes(0, Duration.ofMinutes(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LimiteDeRequisicoes(1, Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
