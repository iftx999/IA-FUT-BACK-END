package br.com.gestaofutebol.identidade.adaptadores.web;

import br.com.gestaofutebol.identidade.aplicacao.ConsultaUsuarios;
import br.com.gestaofutebol.identidade.aplicacao.SenhaServico;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Autenticação")
class MeController {

    private final ConsultaUsuarios consulta;
    private final SenhaServico senhas;

    MeController(ConsultaUsuarios consulta, SenhaServico senhas) {
        this.consulta = consulta;
        this.senhas = senhas;
    }

    @Operation(operationId = "obterUsuarioLogado", summary = "Dados do usuário logado e seu perfil")
    @GetMapping("/api/v1/me")
    UsuarioResposta me(@AuthenticationPrincipal Jwt jwt) {
        return UsuarioResposta.de(consulta.porId(UUID.fromString(jwt.getSubject())));
    }

    @Operation(
            operationId = "trocarSenha",
            summary = "Trocar a própria senha",
            description = "Encerra todas as sessões, inclusive a atual: entre de novo com a senha nova.")
    @PostMapping("/api/v1/me/senha")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void trocarSenha(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody TrocarSenhaRequisicao requisicao) {
        senhas.trocar(UUID.fromString(jwt.getSubject()), requisicao.senhaAtual(), requisicao.senhaNova());
    }
}
