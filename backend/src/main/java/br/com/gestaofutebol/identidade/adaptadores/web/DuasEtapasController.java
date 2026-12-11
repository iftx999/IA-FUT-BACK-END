package br.com.gestaofutebol.identidade.adaptadores.web;

import br.com.gestaofutebol.identidade.aplicacao.SegundoFatorServico;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** A própria verificação em duas etapas (T041). Aberta também a quem precisa ativar para usar o sistema. */
@RestController
@RequestMapping("/api/v1/me/segundo-fator")
@Tag(name = "Autenticação")
class DuasEtapasController {

    private final SegundoFatorServico servico;
    private final CookieDeSessao sessao;

    DuasEtapasController(SegundoFatorServico servico, CookieDeSessao sessao) {
        this.servico = servico;
        this.sessao = sessao;
    }

    @Operation(operationId = "obterDuasEtapas", summary = "Situação da própria verificação em duas etapas")
    @GetMapping
    DuasEtapasResposta estado(@AuthenticationPrincipal Jwt jwt) {
        return DuasEtapasResposta.de(servico.estado(id(jwt)));
    }

    @Operation(
            operationId = "iniciarDuasEtapas",
            summary = "Gerar o segredo para o aplicativo autenticador",
            description = "Pede a senha. Só vale depois de confirmar um código em /ativar.")
    @PostMapping("/iniciar")
    ResponseEntity<InicioDasDuasEtapasResposta> iniciar(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody IniciarDuasEtapasRequisicao requisicao) {
        return semCache(InicioDasDuasEtapasResposta.de(servico.iniciar(id(jwt), requisicao.senha())));
    }

    @Operation(
            operationId = "ativarDuasEtapas",
            summary = "Ativar a verificação com um código do aplicativo",
            description = "Encerra as sessões abertas, devolve uma nova e os códigos de recuperação.")
    @PostMapping("/ativar")
    ResponseEntity<DuasEtapasAtivadasResposta> ativar(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CodigoRequisicao requisicao) {
        var ativacao = servico.ativar(id(jwt), requisicao.codigo());
        var nova = ativacao.sessao();
        return sessao.responder(
                nova,
                new DuasEtapasAtivadasResposta(
                        ativacao.codigos(), TokenResposta.de(nova.tokenAcesso(), nova.emitidaEm())));
    }

    @Operation(
            operationId = "renovarCodigosDeRecuperacao",
            summary = "Gerar códigos de recuperação novos; os anteriores deixam de valer")
    @PostMapping("/codigos")
    ResponseEntity<CodigosDeRecuperacaoResposta> codigos(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CodigoRequisicao requisicao) {
        return semCache(new CodigosDeRecuperacaoResposta(servico.renovarCodigos(id(jwt), requisicao.codigo())));
    }

    @Operation(
            operationId = "desativarDuasEtapas",
            summary = "Desativar a própria verificação, com um código",
            description = "Recusado (409) quando o perfil exige a verificação.")
    @PostMapping("/desativar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void desativar(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CodigoRequisicao requisicao) {
        servico.desativar(id(jwt), requisicao.codigo());
    }

    private static <T> ResponseEntity<T> semCache(T corpo) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(corpo);
    }

    private static UUID id(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
