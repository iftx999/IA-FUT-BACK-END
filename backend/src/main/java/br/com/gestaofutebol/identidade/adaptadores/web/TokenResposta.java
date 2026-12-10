package br.com.gestaofutebol.identidade.adaptadores.web;

import br.com.gestaofutebol.identidade.dominio.TokenAcesso;
import java.time.Duration;
import java.time.Instant;

/**
 * Token de acesso devolvido no corpo. O token de renovação vai só no cookie HttpOnly, fora do alcance
 * de JavaScript.
 */
public record TokenResposta(String tokenAcesso, String tipo, long expiraEmSegundos) {

    @Override
    public String toString() {
        return "TokenResposta[tipo=" + tipo + ", expiraEmSegundos=" + expiraEmSegundos + "]";
    }

    static TokenResposta de(TokenAcesso token, Instant agora) {
        long segundos = Math.max(0, Duration.between(agora, token.expiraEm()).toSeconds());
        return new TokenResposta(token.valor(), "Bearer", segundos);
    }
}
