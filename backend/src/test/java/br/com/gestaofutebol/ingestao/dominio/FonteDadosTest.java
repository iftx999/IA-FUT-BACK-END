package br.com.gestaofutebol.ingestao.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class FonteDadosTest {

    private static FonteDados fonte(BigDecimal peso, List<Duration> antecedencias) {
        return new FonteDados(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "  CBF  ",
                TipoDeFonte.OFICIAL,
                "https://cbf.example",
                "teste",
                peso,
                ModoDeUso.ALIMENTA_RELATORIO,
                true,
                antecedencias);
    }

    @Test
    void ordenaAsAntecedenciasDaMaisCedoParaAMaisPerto() {
        var f = fonte(BigDecimal.ONE, List.of(Duration.ofHours(2), Duration.ofHours(48), Duration.ofHours(24)));
        assertThat(f.antecedencias()).containsExactly(Duration.ofHours(48), Duration.ofHours(24), Duration.ofHours(2));
        assertThat(f.maiorAntecedencia()).isEqualTo(Duration.ofHours(48));
        assertThat(f.nome()).isEqualTo("CBF");
    }

    @Test
    void mudarOHorarioEDado() {
        var f = fonte(BigDecimal.ONE, List.of(Duration.ofHours(24)));
        assertThat(f.comAntecedencias(List.of(Duration.ofHours(6))).antecedencias())
                .containsExactly(Duration.ofHours(6));
    }

    @Test
    void recusaHorarioInvalido() {
        assertThatThrownBy(() -> fonte(BigDecimal.ONE, List.of(Duration.ZERO)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> fonte(BigDecimal.ONE, List.of(Duration.ofDays(31))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> fonte(BigDecimal.ONE, List.of(Duration.ofHours(2), Duration.ofHours(2))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> fonte(BigDecimal.ONE, Collections.nCopies(11, Duration.ofHours(1))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void pesoVaiDeZeroAUm() {
        assertThatThrownBy(() -> fonte(new BigDecimal("1.01"), List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> fonte(new BigDecimal("-0.1"), List.of())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void coletaDepoisDoInicioEAntecedenciaNegativaAteSeteDias() {
        var f = fonte(BigDecimal.ONE, List.of(Duration.ofHours(-3), Duration.ofHours(24), Duration.ofHours(-24)));
        assertThat(f.antecedencias())
                .containsExactly(Duration.ofHours(24), Duration.ofHours(-3), Duration.ofHours(-24));
        assertThat(f.maiorAntecedencia()).isEqualTo(Duration.ofHours(24));
        assertThat(f.maiorEsperaAposOJogo()).isEqualTo(Duration.ofHours(24));
        var soDepois = fonte(BigDecimal.ONE, List.of(Duration.ofHours(-3)));
        assertThat(soDepois.maiorAntecedencia()).isZero();
        assertThat(fonte(BigDecimal.ONE, List.of(Duration.ofHours(2))).maiorEsperaAposOJogo())
                .isZero();
        assertThatThrownBy(() -> fonte(BigDecimal.ONE, List.of(Duration.ofDays(-8))))
                .hasMessageContaining("7 dias depois");
        assertThatThrownBy(() -> fonte(BigDecimal.ONE, List.of(Duration.ZERO)))
                .hasMessageContaining("antes ou depois do início");
    }
}
