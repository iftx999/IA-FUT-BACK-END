package br.com.gestaofutebol.ingestao.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PoliticaDeNovaTentativaTest {

    private final PoliticaDeNovaTentativa politica =
            new PoliticaDeNovaTentativa(4, Duration.ofSeconds(5), 2, Duration.ofSeconds(30));

    @ParameterizedTest(name = "depois de {0} falha(s) espera {1} s")
    @CsvSource({"1, 5", "2, 10", "3, 20", "4, 30", "10, 30"})
    void esperaCresceAteOMaximo(int feitas, long segundos) {
        assertThat(politica.esperaApos(feitas)).isEqualTo(Duration.ofSeconds(segundos));
    }

    @Test
    void tentaAteOLimiteContandoAPrimeira() {
        var falha = new IllegalStateException("fora do ar");
        assertThat(politica.podeTentarDeNovo(1, falha)).isTrue();
        assertThat(politica.podeTentarDeNovo(3, falha)).isTrue();
        assertThat(politica.podeTentarDeNovo(4, falha)).isFalse();
    }

    @Test
    void falhaRecusadaNaoSeRepete() {
        assertThat(politica.podeTentarDeNovo(1, new ColetaRecusadaException("credencial inválida")))
                .isFalse();
    }

    @Test
    void multiplicadorUmMantemAEsperaConstante() {
        var constante = new PoliticaDeNovaTentativa(3, Duration.ofSeconds(2), 1, Duration.ofSeconds(2));
        assertThat(constante.esperaApos(3)).isEqualTo(Duration.ofSeconds(2));
    }

    @Test
    void recusaConfiguracaoInvalida() {
        assertThatThrownBy(() -> new PoliticaDeNovaTentativa(0, Duration.ZERO, 2, Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PoliticaDeNovaTentativa(3, Duration.ofSeconds(1), 0.5, Duration.ofSeconds(5)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PoliticaDeNovaTentativa(3, Duration.ofSeconds(10), 2, Duration.ofSeconds(5)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> politica.esperaApos(0)).isInstanceOf(IllegalArgumentException.class);
    }
}
