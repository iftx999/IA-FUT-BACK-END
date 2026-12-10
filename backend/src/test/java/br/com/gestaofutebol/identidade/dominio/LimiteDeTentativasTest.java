package br.com.gestaofutebol.identidade.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class LimiteDeTentativasTest {

    private static final Instant AGORA = Instant.parse("2026-12-10T12:00:00Z");
    private final LimiteDeTentativas limite = new LimiteDeTentativas(3, Duration.ofMinutes(15));

    @Test
    void cabeEnquantoNaoChegaAoMaximo() {
        assertThat(limite.espera(List.of(), AGORA)).isEmpty();
        assertThat(limite.espera(List.of(haMinutos(1), haMinutos(2)), AGORA)).isEmpty();
    }

    @Test
    void esperaAteATentativaMaisAntigaDoLimiteSairDaJanela() {
        assertThat(limite.espera(List.of(haMinutos(1), haMinutos(2), haMinutos(10)), AGORA))
                .contains(Duration.ofMinutes(5));
    }

    @Test
    void recusaConfiguracaoSemSentido() {
        assertThatThrownBy(() -> new LimiteDeTentativas(0, Duration.ofMinutes(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LimiteDeTentativas(1, Duration.ZERO)).isInstanceOf(IllegalArgumentException.class);
    }

    private static Instant haMinutos(int minutos) {
        return AGORA.minus(Duration.ofMinutes(minutos));
    }
}
