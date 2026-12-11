package br.com.gestaofutebol.identidade.adaptadores.web;

import br.com.gestaofutebol.identidade.aplicacao.ConsultaUsuarios;
import br.com.gestaofutebol.identidade.aplicacao.SenhaServico;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Autenticação")
class MeController {

    private final ConsultaUsuarios consulta;
    private final SenhaServico senhas;
    private final CookieDeSessao sessao;

    MeController(ConsultaUsuarios consulta, SenhaServico senhas, CookieDeSessao sessao) {
        this.consulta = consulta;
        this.senhas = senhas;
        this.sessao = sessao;
    }

    @Operation(operationId = "obterUsuarioLogado", summary = "Dados do usuário logado e seu perfil")
    @GetMapping("/api/v1/me")
    UsuarioResposta me(@AuthenticationPrincipal Jwt jwt) {
        return UsuarioResposta.de(consulta.porId(UUID.fromString(jwt.getSubject())), !jwt.hasClaim("perfil"));
    }

    @Operation(
            operationId = "trocarSenha",
            summary = "Trocar a própria senha",
            description = "Encerra as sessões abertas e devolve uma nova para quem trocou.")
    @PostMapping("/api/v1/me/senha")
    ResponseEntity<TokenResposta> trocarSenha(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody TrocarSenhaRequisicao requisicao) {
        return sessao.responder(
                senhas.trocar(UUID.fromString(jwt.getSubject()), requisicao.senhaAtual(), requisicao.senhaNova()));
    }
}
