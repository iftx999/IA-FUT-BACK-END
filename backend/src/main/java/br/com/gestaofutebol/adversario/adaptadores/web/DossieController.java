package br.com.gestaofutebol.adversario.adaptadores.web;

import br.com.gestaofutebol.adversario.aplicacao.DossieDoAdversarioServico;
import br.com.gestaofutebol.compartilhado.adaptadores.web.PaginaResposta;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Dossiê do adversário (T024): métricas calculadas por código, versionadas por partida. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Adversário")
@Validated
class DossieController {

    private final DossieDoAdversarioServico servico;

    DossieController(DossieDoAdversarioServico servico) {
        this.servico = servico;
    }

    @Operation(
            operationId = "gerarDossieDoAdversario",
            summary = "Calcula o dossiê do adversário da partida e grava como nova versão"
                    + " (GESTOR, COMISSAO_TECNICA e ANALISTA)")
    @PostMapping("/partidas/{partidaId}/dossies")
    ResponseEntity<DossieDoAdversarioResposta> gerar(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID partidaId) {
        var gerado = servico.gerar(partidaId, UUID.fromString(jwt.getSubject()));
        return ResponseEntity.created(URI.create("/api/v1/dossies/" + gerado.id()))
                .body(DossieDoAdversarioResposta.de(gerado));
    }

    @Operation(
            operationId = "listarDossiesDoAdversario",
            summary = "Versões do dossiê da partida, da mais nova (GESTOR, COMISSAO_TECNICA e ANALISTA)")
    @GetMapping("/partidas/{partidaId}/dossies")
    PaginaResposta<VersaoDoDossieResposta> versoes(
            @PathVariable UUID partidaId,
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "20") @Min(1) @Max(PedidoPagina.TAMANHO_MAXIMO) int tamanho) {
        return PaginaResposta.de(
                servico.versoes(partidaId, new PedidoPagina(pagina, tamanho)), VersaoDoDossieResposta::de);
    }

    @Operation(
            operationId = "obterDossieDoAdversario",
            summary = "Uma versão do dossiê, com a origem de cada métrica (GESTOR, COMISSAO_TECNICA e ANALISTA)")
    @GetMapping("/dossies/{id}")
    DossieDoAdversarioResposta obter(@PathVariable UUID id) {
        return DossieDoAdversarioResposta.de(servico.porId(id));
    }
}
