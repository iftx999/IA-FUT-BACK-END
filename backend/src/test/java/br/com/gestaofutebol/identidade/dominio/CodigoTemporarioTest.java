package br.com.gestaofutebol.identidade.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CodigoTemporarioTest {

    private static final String SEGREDO = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";
    private static final Instant AGORA = Instant.parse("2026-12-11T12:00:10Z");
    private static final long PASSO = AGORA.getEpochSecond() / CodigoTemporario.SEGUNDOS;

    /** Apêndice B da RFC 6238 (SHA-1), com os 6 últimos números dos 8 de lá. */
    @ParameterizedTest
    @CsvSource({
        "59, 287082",
        "1111111109, 081804",
        "1111111111, 050471",
        "1234567890, 005924",
        "2000000000, 279037",
        "20000000000, 353130"
    })
    void confereComOsVetoresDaRfc(long segundos, String codigo) {
        assertThat(CodigoTemporario.base32("12345678901234567890".getBytes(StandardCharsets.US_ASCII)))
                .isEqualTo(SEGREDO);
        assertThat(CodigoTemporario.codigo(SEGREDO, segundos / CodigoTemporario.SEGUNDOS))
                .isEqualTo(codigo);
    }

    @Test
    void aceitaOIntervaloVizinhoEDizQualFoi() {
        for (long passo = PASSO - 1; passo <= PASSO + 1; passo++) {
            assertThat(CodigoTemporario.passoDe(SEGREDO, CodigoTemporario.codigo(SEGREDO, passo), AGORA))
                    .hasValue(passo);
        }
        for (long passo : new long[] {PASSO - 2, PASSO + 2}) {
            assertThat(CodigoTemporario.passoDe(SEGREDO, CodigoTemporario.codigo(SEGREDO, passo), AGORA))
                    .isEmpty();
        }
        assertThat(CodigoTemporario.passoDe(SEGREDO, "", AGORA)).isEmpty();
        assertThat(CodigoTemporario.passoDe(SEGREDO, "ação", AGORA)).isEmpty();
    }

    @Test
    void segredoTem160BitsENaoSeRepete() {
        assertThat(CodigoTemporario.novoSegredo()).matches("[A-Z2-7]{32}").isNotEqualTo(CodigoTemporario.novoSegredo());
    }

    @Test
    void codigosDeRecuperacaoSaoDiferentesEAceitamOJeitoDeDigitar() {
        assertThat(CodigoDeRecuperacao.novos())
                .hasSize(10)
                .doesNotHaveDuplicates()
                .allMatch(c -> c.matches("[A-HJKMNP-Z2-9]{5}-[A-HJKMNP-Z2-9]{5}"));
        assertThat(CodigoDeRecuperacao.normalizar(" abcde-fgh jk")).isEqualTo("ABCDEFGHJK");
        assertThat(CodigoDeRecuperacao.normalizar(null)).isEmpty();
    }
}
