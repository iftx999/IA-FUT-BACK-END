package br.com.gestaofutebol.identidade.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TokenRenovacaoTest {

    private static final Instant AGORA = Instant.parse("2026-01-10T12:00:00Z");

    @Test
    void guardaSoOHashDoValorBruto() {
        String bruto = TokenRenovacao.gerarValorBruto();
        TokenRenovacao token = TokenRenovacao.novo(UUID.randomUUID(), bruto, AGORA.plusSeconds(60));
        assertThat(token.hash()).hasSize(64).isNotEqualTo(bruto).isEqualTo(TokenRenovacao.hashDe(bruto));
    }

    @Test
    void valoresGeradosSaoUnicosESeguroParaCookie() {
        Set<String> valores = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            valores.add(TokenRenovacao.gerarValorBruto());
        }
        assertThat(valores).hasSize(1000).allMatch(v -> v.matches("[A-Za-z0-9_-]{43}"));
    }

    @Test
    void ciclodeVida() {
        TokenRenovacao token = TokenRenovacao.novo(UUID.randomUUID(), "x", AGORA.plusSeconds(60));
        assertThat(token.utilizavel(AGORA)).isTrue();
        assertThat(token.expirado(AGORA.plusSeconds(60))).isTrue();
        assertThat(token.utilizavel(AGORA.plusSeconds(60))).isFalse();

        token.revogar(AGORA);
        assertThat(token.revogado()).isTrue();
        assertThat(token.utilizavel(AGORA)).isFalse();

        token.revogar(AGORA.plusSeconds(10));
        assertThat(token.revogadoEm()).as("revogar de novo não altera a data").isEqualTo(AGORA);
    }
}
