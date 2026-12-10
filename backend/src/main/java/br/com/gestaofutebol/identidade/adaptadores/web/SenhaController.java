package br.com.gestaofutebol.identidade.adaptadores.web;

import br.com.gestaofutebol.identidade.aplicacao.SenhaServico;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Senha por link (convite e recuperação). Público: quem chama ainda não tem sessão. */
@RestController
@RequestMapping("/api/v1/auth/senha")
@Tag(name = "Autenticação")
@SecurityRequirements
class SenhaController {

    private final SenhaServico senhas;

    SenhaController(SenhaServico senhas) {
        this.senhas = senhas;
    }

    @Operation(operationId = "obterPoliticaDeSenha", summary = "Regra das senhas novas")
    @GetMapping("/politica")
    PoliticaDeSenhaResposta politica() {
        return new PoliticaDeSenhaResposta(senhas.politica().tamanhoMinimo());
    }

    @Operation(
            operationId = "pedirRecuperacaoDeSenha",
            summary = "Pedir um link para definir a senha de novo",
            description = "Responde sempre igual, exista ou não o e-mail.")
    @PostMapping("/esqueci")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void esqueci(@Valid @RequestBody EsqueciASenhaRequisicao requisicao) {
        senhas.exigirEmail();
        senhas.enviarRecuperacao(requisicao.email());
    }

    @Operation(
            operationId = "abrirLinkDeSenha",
            summary = "Dados de um link de convite ou recuperação",
            description = "Não gasta o link. Link vencido, usado ou inexistente devolve 410.")
    @PostMapping("/link")
    ResponseEntity<LinkDeSenhaResposta> link(@Valid @RequestBody LinkDeSenhaRequisicao requisicao) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(LinkDeSenhaResposta.de(senhas.abrirLink(requisicao.token())));
    }

    @Operation(
            operationId = "definirSenha",
            summary = "Definir a senha pelo link",
            description = "Uso único. Encerra as sessões abertas do usuário.")
    @PostMapping("/definir")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void definir(@Valid @RequestBody DefinirSenhaRequisicao requisicao) {
        senhas.definirPeloLink(requisicao.token(), requisicao.senha());
    }
}
