package br.com.gestaofutebol.importacao.adaptadores.web;

import br.com.gestaofutebol.compartilhado.adaptadores.web.PaginaResposta;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.importacao.aplicacao.RevisaoDeNomes;
import br.com.gestaofutebol.importacao.dominio.TipoDeEntidade;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Fila de revisão de nomes e resultado da importação das coletas (T013). ANALISTA e GESTOR. */
@RestController
@RequestMapping("/api/v1/importacao")
@Tag(name = "Importação")
@Validated
class ImportacaoController {

    private final RevisaoDeNomes revisao;

    ImportacaoController(RevisaoDeNomes revisao) {
        this.revisao = revisao;
    }

    @Operation(
            operationId = "listarNomesEmRevisao",
            summary = "Nomes da fonte à espera de revisão, dos mais antigos (ANALISTA e GESTOR)")
    @GetMapping("/revisao")
    PaginaResposta<NomeEmRevisaoResposta> pendentes(
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "20") @Min(1) @Max(PedidoPagina.TAMANHO_MAXIMO) int tamanho) {
        return PaginaResposta.de(revisao.pendentes(new PedidoPagina(pagina, tamanho)), NomeEmRevisaoResposta::de);
    }

    @Operation(
            operationId = "listarOpcoesDeLigacao",
            summary = "Itens do sistema que podem ser ligados a um nome (ANALISTA e GESTOR)")
    @GetMapping("/opcoes")
    List<OpcaoDeLigacaoResposta> opcoes(
            @Parameter(schema = @Schema(allowableValues = {"COMPETICAO", "TIME", "ATLETA"})) @RequestParam
                    TipoDeEntidade tipo,
            @RequestParam(defaultValue = "") @Size(max = 120) String busca) {
        return revisao.opcoes(tipo, busca).stream()
                .map(OpcaoDeLigacaoResposta::de)
                .toList();
    }

    @Operation(
            operationId = "ligarNomeDaFonte",
            summary = "Liga o nome da fonte a um item do sistema e reimporta o que esperava (ANALISTA e GESTOR)")
    @PutMapping("/revisao/{id}")
    ResolucaoDeNomeResposta ligar(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody LigacaoDeNomeRequisicao requisicao) {
        var ligada = revisao.ligar(UUID.fromString(jwt.getSubject()), id, requisicao.entidadeId());
        return ResolucaoDeNomeResposta.de(ligada, revisao.contarPendentes());
    }

    @Operation(
            operationId = "ignorarNomeDaFonte",
            summary = "Marca o nome como sem correspondência no sistema (ANALISTA e GESTOR)")
    @PostMapping("/revisao/{id}/ignorar")
    ResolucaoDeNomeResposta ignorar(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        var ignorada = revisao.ignorar(UUID.fromString(jwt.getSubject()), id);
        return ResolucaoDeNomeResposta.de(ignorada, revisao.contarPendentes());
    }

    @Operation(
            operationId = "listarImportacoes",
            summary = "Resultado da importação das coletas, da mais recente (ANALISTA e GESTOR)")
    @GetMapping("/coletas")
    PaginaResposta<ImportacaoDeColetaResposta> importacoes(
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "20") @Min(1) @Max(PedidoPagina.TAMANHO_MAXIMO) int tamanho) {
        return PaginaResposta.de(
                revisao.importacoes(new PedidoPagina(pagina, tamanho)), ImportacaoDeColetaResposta::de);
    }
}
