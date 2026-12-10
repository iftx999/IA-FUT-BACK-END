package br.com.gestaofutebol.identidade.adaptadores.web;

import br.com.gestaofutebol.identidade.aplicacao.ConsultaUsuarios;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Autenticação")
class MeController {

    private final ConsultaUsuarios consulta;

    MeController(ConsultaUsuarios consulta) {
        this.consulta = consulta;
    }

    @Operation(operationId = "obterUsuarioLogado", summary = "Dados do usuário logado e seu perfil")
    @GetMapping("/api/v1/me")
    UsuarioResposta me(@AuthenticationPrincipal Jwt jwt) {
        return UsuarioResposta.de(consulta.porId(UUID.fromString(jwt.getSubject())));
    }
}
