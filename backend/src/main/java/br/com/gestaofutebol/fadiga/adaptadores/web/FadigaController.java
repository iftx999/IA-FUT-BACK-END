package br.com.gestaofutebol.fadiga.adaptadores.web;

import br.com.gestaofutebol.fadiga.aplicacao.FadigaServico;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Fadiga por regras configuráveis (T017). */
@RestController
@RequestMapping("/api/v1/fadiga")
@Tag(name = "Fadiga")
class FadigaController {

    private final FadigaServico fadiga;

    FadigaController(FadigaServico fadiga) {
        this.fadiga = fadiga;
    }

    @Operation(
            operationId = "listarFadiga",
            summary = "Nível de fadiga e motivo de cada atleta ativo na data (padrão: hoje); todos os perfis")
    @GetMapping
    FadigaResposta listar(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        return FadigaResposta.de(fadiga.avaliar(data));
    }

    @Operation(
            operationId = "obterRegrasDeFadiga",
            summary = "Regras de fadiga do clube (GESTOR, PREPARACAO_FISICA e COMISSAO_TECNICA)")
    @GetMapping("/regras")
    RegrasDeFadigaResposta regras() {
        return RegrasDeFadigaResposta.de(fadiga.regras());
    }

    @Operation(
            operationId = "salvarRegrasDeFadiga",
            summary = "Substitui as regras de fadiga do clube (GESTOR e PREPARACAO_FISICA)")
    @PutMapping("/regras")
    RegrasDeFadigaResposta salvar(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody RegrasDeFadigaRequisicao requisicao) {
        return RegrasDeFadigaResposta.de(fadiga.salvar(UUID.fromString(jwt.getSubject()), requisicao.paraDominio()));
    }
}
