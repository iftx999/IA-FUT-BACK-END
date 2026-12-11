package br.com.gestaofutebol.identidade.adaptadores.web;

import br.com.gestaofutebol.identidade.adaptadores.seguranca.PropriedadesSeguranca;
import br.com.gestaofutebol.identidade.aplicacao.SessaoEmitida;
import java.time.Duration;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

/**
 * Resposta que abre sessão: o token de acesso vai no corpo e o de renovação no cookie HttpOnly, que o
 * navegador só devolve em {@code /api/v1/auth}.
 */
@Component
class CookieDeSessao {

    private static final String CAMINHO = "/api/v1/auth";

    private final PropriedadesSeguranca propriedades;

    CookieDeSessao(PropriedadesSeguranca propriedades) {
        this.propriedades = propriedades;
    }

    ResponseEntity<TokenResposta> responder(SessaoEmitida sessao) {
        return responder(sessao, TokenResposta.de(sessao.tokenAcesso(), sessao.emitidaEm()));
    }

    <T> ResponseEntity<T> responder(SessaoEmitida sessao, T corpo) {
        Duration validade = Duration.between(sessao.emitidaEm(), sessao.renovacaoExpiraEm());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, cookie(sessao.tokenRenovacao(), validade))
                .body(corpo);
    }

    String apagar() {
        return cookie("", Duration.ZERO);
    }

    private String cookie(String valor, Duration validade) {
        return ResponseCookie.from(propriedades.cookie().nome(), valor)
                .httpOnly(true)
                .secure(propriedades.cookie().seguro())
                .sameSite("Strict")
                .path(CAMINHO)
                .maxAge(validade)
                .build()
                .toString();
    }
}
