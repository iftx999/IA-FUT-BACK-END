package br.com.gestaofutebol.compartilhado.adaptadores;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.gestaofutebol.compartilhado.adaptadores.persistencia.ContextoDeClubeAtual;
import br.com.gestaofutebol.compartilhado.aplicacao.SemContextoDeClubeException;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class ContextoDeClubeAtualTest {

    private final ContextoDeClubeAtual contexto = new ContextoDeClubeAtual();
    private final UUID clubeA = UUID.randomUUID();
    private final UUID clubeB = UUID.randomUUID();

    @AfterEach
    void limpar() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void semNadaNaoHaClube() {
        assertThat(contexto.clubeAtualOpcional()).isEmpty();
        assertThatThrownBy(contexto::clubeAtual).isInstanceOf(SemContextoDeClubeException.class);
    }

    @Test
    void leOClubeDoToken() {
        autenticarCom(clubeA.toString());
        assertThat(contexto.clubeAtual()).isEqualTo(clubeA);
    }

    @Test
    void claimInvalidaNaoViraClube() {
        autenticarCom("nao-e-uuid");
        assertThat(contexto.clubeAtualOpcional()).isEmpty();
    }

    @Test
    void executarComoTemPrioridadeERestauraOAnterior() {
        autenticarCom(clubeA.toString());
        UUID dentro = contexto.executarComo(clubeB, () -> {
            UUID aninhado = contexto.executarComo(clubeA, contexto::clubeAtual);
            assertThat(aninhado).isEqualTo(clubeA);
            return contexto.clubeAtual();
        });
        assertThat(dentro).isEqualTo(clubeB);
        assertThat(contexto.clubeAtual()).isEqualTo(clubeA);
    }

    @Test
    void executarComoLimpaMesmoComErro() {
        assertThatThrownBy(() -> contexto.executarComo(clubeA, () -> {
                    throw new IllegalStateException("falha");
                }))
                .isInstanceOf(IllegalStateException.class);
        assertThat(contexto.clubeAtualOpcional()).isEmpty();
    }

    private static void autenticarCom(String clube) {
        Jwt jwt = Jwt.withTokenValue("t")
                .header("alg", "HS256")
                .subject("u")
                .claim("clube", clube)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(60))
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }
}
