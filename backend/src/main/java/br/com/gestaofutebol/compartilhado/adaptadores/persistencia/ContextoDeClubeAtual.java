package br.com.gestaofutebol.compartilhado.adaptadores.persistencia;

import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/** Contexto definido explicitamente na thread ou, na falta dele, a claim {@code clube} do JWT. */
@Component
public class ContextoDeClubeAtual implements ContextoDeClube {

    public static final String CLAIM_CLUBE = "clube";

    private static final ThreadLocal<UUID> DEFINIDO = new ThreadLocal<>();

    @Override
    public Optional<UUID> clubeAtualOpcional() {
        UUID definido = DEFINIDO.get();
        return definido != null ? Optional.of(definido) : doToken();
    }

    @Override
    public <T> T executarComo(UUID clubeId, Supplier<T> acao) {
        UUID anterior = DEFINIDO.get();
        DEFINIDO.set(java.util.Objects.requireNonNull(clubeId, "clubeId"));
        try {
            return acao.get();
        } finally {
            if (anterior == null) {
                DEFINIDO.remove();
            } else {
                DEFINIDO.set(anterior);
            }
        }
    }

    private static Optional<UUID> doToken() {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        if (!(autenticacao instanceof JwtAuthenticationToken jwt)) {
            return Optional.empty();
        }
        String clube = jwt.getToken().getClaimAsString(CLAIM_CLUBE);
        if (clube == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(clube));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
