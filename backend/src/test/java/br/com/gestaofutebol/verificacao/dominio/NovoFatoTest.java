package br.com.gestaofutebol.verificacao.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class NovoFatoTest {

    @Test
    void descartaCamposNulosECortaDescricaoLonga() {
        var valor = new HashMap<String, String>();
        valor.put("atleta", "João");
        valor.put("minuto", null);
        var fato = new NovoFato(TipoDeFato.CARTAO, "c-1", valor, "x".repeat(400), null, null, null);
        assertThat(fato.valor()).containsExactly(Map.entry("atleta", "João"));
        assertThat(fato.descricao()).hasSize(NovoFato.TAMANHO_MAXIMO_DESCRICAO);
        assertThat(fato.times()).isEmpty();
    }

    @Test
    void exigeChaveDaFonteEDescricao() {
        assertThatThrownBy(() -> new NovoFato(TipoDeFato.RESULTADO, " ", Map.of(), "d", null, null, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new NovoFato(TipoDeFato.RESULTADO, "j", Map.of(), "", null, null, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
