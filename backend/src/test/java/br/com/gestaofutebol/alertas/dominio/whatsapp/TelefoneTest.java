package br.com.gestaofutebol.alertas.dominio.whatsapp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class TelefoneTest {

    @ParameterizedTest
    @CsvSource({
        "(85) 99999-8888, 5585999998888",
        "85999998888, 5585999998888",
        "+55 85 99999 8888, 5585999998888",
        "5585999998888, 5585999998888",
        // DDD 55 (RS), sem o código do país.
        "55 99999-8888, 5555999998888",
        "+351 912 345 678, 351912345678"
    })
    void aceitaComoAsPessoasDigitam(String digitado, String numero) {
        assertThat(Telefone.digitado(digitado).numero()).isEqualTo(numero);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "",
                "99999-8888",
                "(85) 3222-1111",
                "+55 85 3222 1111",
                "85 99999-888a",
                "+0123456789",
                "08599999888"
            })
    void recusaFixoIncompletoELixoSemRepetirONumero(String digitado) {
        assertThatThrownBy(() -> Telefone.digitado(digitado))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("informe um celular válido");
    }

    @Test
    void nuncaSaiInteiroNoTexto() {
        assertThat(Telefone.digitado("85999998888")).hasToString("•••• 8888");
    }

    @Test
    void contaAntigaSemONonoDigitoEoMesmoNumero() {
        assertThat(new Telefone("558599998888").canonico()).isEqualTo(new Telefone("5585999998888").canonico());
        assertThat(new Telefone("351912345678").canonico()).isEqualTo("351912345678");
    }
}
