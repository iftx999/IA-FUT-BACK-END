package br.com.gestaofutebol.identidade.adaptadores.web;

import br.com.gestaofutebol.identidade.adaptadores.seguranca.PropriedadesSeguranca;
import br.com.gestaofutebol.identidade.aplicacao.AutenticacaoServico;
import br.com.gestaofutebol.identidade.aplicacao.SessaoEmitida;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.Duration;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Autenticação")
@SecurityRequirements // endpoints públicos: sem bearer no contrato
class AutenticacaoController {

    static final String CAMINHO_COOKIE = "/api/v1/auth";

    private final AutenticacaoServico autenticacao;
    private final PropriedadesSeguranca propriedades;

    AutenticacaoController(AutenticacaoServico autenticacao, PropriedadesSeguranca propriedades) {
        this.autenticacao = autenticacao;
        this.propriedades = propriedades;
    }

    @Operation(
            operationId = "entrar",
            summary = "Entrar com e-mail e senha",
            description = "Devolve o token de acesso e grava o token de renovação em cookie HttpOnly. "
                    + "Credencial inválida devolve 401 sem indicar qual campo falhou.")
    @PostMapping("/login")
    ResponseEntity<TokenResposta> entrar(@Valid @RequestBody LoginRequisicao requisicao) {
        return comSessao(autenticacao.entrar(requisicao.email(), requisicao.senha()));
    }

    @Operation(
            operationId = "renovarSessao",
            summary = "Renovar a sessão usando o cookie de renovação (rotação a cada uso)")
    @PostMapping("/renovar")
    ResponseEntity<TokenResposta> renovar(
            @CookieValue(name = "${gf.seguranca.cookie.nome}", required = false) String cookie) {
        return comSessao(autenticacao.renovar(cookie));
    }

    @Operation(operationId = "sair", summary = "Sair: revoga a sessão de renovação e apaga o cookie")
    @PostMapping("/sair")
    ResponseEntity<Void> sair(@CookieValue(name = "${gf.seguranca.cookie.nome}", required = false) String cookie) {
        autenticacao.sair(cookie);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString())
                .build();
    }

    private ResponseEntity<TokenResposta> comSessao(SessaoEmitida sessao) {
        Duration validade = Duration.between(sessao.emitidaEm(), sessao.renovacaoExpiraEm());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(
                        HttpHeaders.SET_COOKIE,
                        cookie(sessao.tokenRenovacao(), validade).toString())
                .body(TokenResposta.de(sessao.tokenAcesso(), sessao.emitidaEm()));
    }

    private ResponseCookie cookie(String valor, Duration validade) {
        return ResponseCookie.from(propriedades.cookie().nome(), valor)
                .httpOnly(true)
                .secure(propriedades.cookie().seguro())
                .sameSite("Strict")
                .path(CAMINHO_COOKIE)
                .maxAge(validade)
                .build();
    }
}
