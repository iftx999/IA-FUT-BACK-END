package br.com.gestaofutebol.identidade.adaptadores.web;

import br.com.gestaofutebol.identidade.aplicacao.AutenticacaoServico;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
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

    private final AutenticacaoServico autenticacao;
    private final CookieDeSessao sessao;

    AutenticacaoController(AutenticacaoServico autenticacao, CookieDeSessao sessao) {
        this.autenticacao = autenticacao;
        this.sessao = sessao;
    }

    @Operation(
            operationId = "entrar",
            summary = "Entrar com e-mail e senha",
            description = "Devolve o token de acesso e grava o token de renovação em cookie HttpOnly. "
                    + "Credencial inválida devolve 401 sem indicar qual campo falhou. Com a verificação em duas etapas "
                    + "ativa, a senha certa sem código devolve 401 com segundoFator = EXIGIDO.")
    @PostMapping("/login")
    ResponseEntity<TokenResposta> entrar(@Valid @RequestBody LoginRequisicao requisicao) {
        return sessao.responder(autenticacao.entrar(requisicao.email(), requisicao.senha(), requisicao.codigo()));
    }

    @Operation(
            operationId = "renovarSessao",
            summary = "Renovar a sessão usando o cookie de renovação (rotação a cada uso)")
    @PostMapping("/renovar")
    ResponseEntity<TokenResposta> renovar(
            @CookieValue(name = "${gf.seguranca.cookie.nome}", required = false) String cookie) {
        return sessao.responder(autenticacao.renovar(cookie));
    }

    @Operation(operationId = "sair", summary = "Sair: revoga a sessão de renovação e apaga o cookie")
    @PostMapping("/sair")
    ResponseEntity<Void> sair(@CookieValue(name = "${gf.seguranca.cookie.nome}", required = false) String cookie) {
        autenticacao.sair(cookie);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, sessao.apagar())
                .build();
    }
}
