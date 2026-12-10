package br.com.gestaofutebol.clube.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class ClubeTest {

    private final Clube clube = new Clube(UUID.randomUUID(), UUID.randomUUID(), "Clube", Serie.A);

    @Test
    void atualizaDadosBasicosMantendoIdETime() {
        Clube novo = clube.comDadosBasicos("  Outro Nome ", Serie.B);
        assertThat(novo.id()).isEqualTo(clube.id());
        assertThat(novo.timeId()).isEqualTo(clube.timeId());
        assertThat(novo.nome()).isEqualTo("Outro Nome");
        assertThat(novo.serie()).isEqualTo(Serie.B);
    }

    @Test
    void recusaNomeVazioOuLongoESerieAusente() {
        assertThatThrownBy(() -> clube.comDadosBasicos(" ", Serie.A)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> clube.comDadosBasicos("x".repeat(121), Serie.A))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> clube.comDadosBasicos("Clube", null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void timeNormalizaSiglaEExigeCampos() {
        Time time = Time.novo(" Esporte Clube ", " ecx ");
        assertThat(time.nome()).isEqualTo("Esporte Clube");
        assertThat(time.sigla()).isEqualTo("ECX");
        assertThatThrownBy(() -> Time.novo("Time", "")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Time.novo("Time", "x".repeat(11))).isInstanceOf(IllegalArgumentException.class);
    }
}
