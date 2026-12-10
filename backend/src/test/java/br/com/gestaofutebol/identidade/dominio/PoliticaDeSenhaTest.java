package br.com.gestaofutebol.identidade.dominio;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PoliticaDeSenhaTest {

    private static final String EMAIL = "ana.lima.gestora@clube.com";
    private final PoliticaDeSenha politica = new PoliticaDeSenha(10);

    @ParameterizedTest
    @ValueSource(strings = {"frase simples", "çãéõ çãéõ 1", "Tr0ca-de-passes"})
    void aceitaSenhaComTamanhoSemExigirSimbolos(String senha) {
        assertThatCode(() -> politica.conferir(senha, EMAIL)).doesNotThrowAnyException();
    }

    @Test
    void recusaCurtaENula() {
        assertThatThrownBy(() -> politica.conferir("123456789", EMAIL)).hasMessageContaining("10 caracteres");
        assertThatThrownBy(() -> politica.conferir(null, EMAIL)).hasMessageContaining("10 caracteres");
    }

    @Test
    void recusaAcimaDoLimiteDoBcryptEmBytes() {
        assertThatCode(() -> politica.conferir("abcd".repeat(18), EMAIL)).doesNotThrowAnyException();
        assertThatThrownBy(() -> politica.conferir("ábcd".repeat(18), EMAIL)).hasMessageContaining("longa demais");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {"1234567890", "Senha12345", "aaaaaaaaaaaa", "ANA.LIMA.GESTORA", "ana.lima.gestora@clube.com"})
    void recusaSenhaObvia(String senha) {
        assertThatThrownBy(() -> politica.conferir(senha, EMAIL)).hasMessageContaining("fácil de adivinhar");
    }

    @Test
    void naoDeixaConfigurarMinimoFraco() {
        assertThatThrownBy(() -> new PoliticaDeSenha(6)).isInstanceOf(IllegalArgumentException.class);
    }
}
