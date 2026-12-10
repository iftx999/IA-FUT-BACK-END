package br.com.gestaofutebol.carga.dominio;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class CargaTreinoTest {

    @Test
    void limites() {
        assertThatCode(() -> CargaTreino.validar(1, 1, BigDecimal.ZERO, null)).doesNotThrowAnyException();
        assertThatCode(() -> CargaTreino.validar(3, 600, new BigDecimal("999999.99"), 10))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> CargaTreino.validar(0, 60, BigDecimal.ONE, null))
                .hasMessageContaining("sessão");
        assertThatThrownBy(() -> CargaTreino.validar(1, 601, BigDecimal.ONE, null))
                .hasMessageContaining("minutos");
        assertThatThrownBy(() -> CargaTreino.validar(1, 60, new BigDecimal("-1"), null))
                .hasMessageContaining("carga");
        assertThatThrownBy(() -> CargaTreino.validar(1, 60, new BigDecimal("1.234"), null))
                .hasMessageContaining("casas decimais");
        assertThatThrownBy(() -> CargaTreino.validar(1, 60, BigDecimal.ONE, -1)).hasMessageContaining("esforço");
    }

    @Test
    void naoAceitaDataFutura() {
        LocalDate hoje = LocalDate.of(2026, 12, 8);
        assertThatCode(() -> CargaTreino.validarData(hoje, hoje)).doesNotThrowAnyException();
        assertThatThrownBy(() -> CargaTreino.validarData(hoje.plusDays(1), hoje))
                .hasMessageContaining("futuro");
    }
}
