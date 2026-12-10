package br.com.gestaofutebol.alertas.dominio;

import static br.com.gestaofutebol.fadiga.dominio.NivelDeFadiga.ALTA;
import static br.com.gestaofutebol.fadiga.dominio.NivelDeFadiga.BAIXA;
import static br.com.gestaofutebol.fadiga.dominio.NivelDeFadiga.MEDIA;
import static br.com.gestaofutebol.fadiga.dominio.NivelDeFadiga.NAO_CALCULADO;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.gestaofutebol.fadiga.dominio.NivelDeFadiga;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class GatilhoDeFadigaTest {

    @ParameterizedTest(name = "mínimo {0}: {1} -> {2} avisa? {3}")
    @CsvSource({
        "ALTA, BAIXA, ALTA, true",
        "ALTA, NAO_CALCULADO, ALTA, true",
        "ALTA, MEDIA, ALTA, true",
        "ALTA, BAIXA, MEDIA, false",
        "ALTA, ALTA, ALTA, false",
        "ALTA, ALTA, MEDIA, false",
        "ALTA, ALTA, NAO_CALCULADO, false",
        "MEDIA, BAIXA, MEDIA, true",
        "MEDIA, MEDIA, ALTA, true",
        "MEDIA, ALTA, MEDIA, false",
        "MEDIA, NAO_CALCULADO, BAIXA, false"
    })
    void sobeAteOMinimo(NivelDeFadiga minimo, NivelDeFadiga anterior, NivelDeFadiga atual, boolean avisa) {
        assertThat(new GatilhoDeFadiga(minimo).dispara(anterior, atual)).isEqualTo(avisa);
    }

    @Test
    void minimoPrecisaSerResultadoDeRegra() {
        assertThatThrownBy(() -> new GatilhoDeFadiga(BAIXA)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new GatilhoDeFadiga(NAO_CALCULADO)).isInstanceOf(IllegalArgumentException.class);
        assertThat(new GatilhoDeFadiga(MEDIA).dispara(BAIXA, ALTA)).isTrue();
    }
}
