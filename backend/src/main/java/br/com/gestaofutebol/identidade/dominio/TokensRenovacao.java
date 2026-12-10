package br.com.gestaofutebol.identidade.dominio;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Porta de persistência dos tokens de renovação. */
public interface TokensRenovacao {

    Optional<TokenRenovacao> porHash(String hash);

    void salvar(TokenRenovacao token);

    /** Revoga todas as sessões ativas do usuário (usado ao detectar reuso de token). */
    void revogarTodosDoUsuario(UUID usuarioId, Instant agora);

    int apagarVencidos(Instant antesDe);
}
