package br.com.gestaofutebol.ingestao.adaptadores.web;

import br.com.gestaofutebol.compartilhado.adaptadores.web.PaginaResposta;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.ingestao.aplicacao.PainelDeFontes;
import br.com.gestaofutebol.ingestao.aplicacao.PropriedadesDaIngestao;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Painel de saúde das fontes (T019). ANALISTA e GESTOR. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Painel de fontes")
@Validated
class PainelDeFontesController {

    private final PainelDeFontes painel;
    private final long janelaDias;

    PainelDeFontesController(PainelDeFontes painel, PropriedadesDaIngestao propriedades) {
        this.painel = painel;
        this.janelaDias = Math.max(1, propriedades.painel().janelaRecente().toDays());
    }

    @Operation(
            operationId = "listarSaudeDasFontes",
            summary = "Estado de cada fonte: status, última coleta, taxa de falha e próxima coleta (ANALISTA e GESTOR)")
    @GetMapping("/painel-de-fontes")
    List<SaudeDaFonteResposta> saude() {
        return painel.saude().stream()
                .map(s -> SaudeDaFonteResposta.de(s, janelaDias))
                .toList();
    }

    @Operation(
            operationId = "listarAcoesNaColeta",
            summary = "Histórico das ações sobre a coleta, da mais recente (ANALISTA e GESTOR)")
    @GetMapping("/painel-de-fontes/historico")
    PaginaResposta<AcaoNaColetaResposta> historico(
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "20") @Min(1) @Max(PedidoPagina.TAMANHO_MAXIMO) int tamanho) {
        return PaginaResposta.de(painel.historico(new PedidoPagina(pagina, tamanho)), AcaoNaColetaResposta::de);
    }

    @Operation(
            operationId = "definirSituacaoDaFonte",
            summary = "Pausa ou ativa a coleta de uma fonte (ANALISTA e GESTOR)")
    @PutMapping("/fontes/{id}/situacao")
    FonteDadosResposta definirSituacao(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody SituacaoDaFonteRequisicao requisicao) {
        return FonteDadosResposta.de(painel.definirAtiva(usuario(jwt), id, requisicao.ativa()));
    }

    @Operation(
            operationId = "reexecutarColeta",
            summary = "Roda de novo a janela da coleta, em segundo plano (ANALISTA e GESTOR)")
    @PostMapping("/coletas/{id}/reexecutar")
    @ResponseStatus(HttpStatus.ACCEPTED)
    ColetaResposta reexecutar(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return ColetaResposta.de(painel.reexecutar(usuario(jwt), id));
    }

    @Operation(
            operationId = "listarConflitosEmRevisao",
            summary = "Conflitos de fontes à espera do analista, dos mais antigos (ANALISTA e GESTOR)")
    @GetMapping("/conflitos")
    PaginaResposta<ConflitoEmRevisaoResposta> conflitos(
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "20") @Min(1) @Max(PedidoPagina.TAMANHO_MAXIMO) int tamanho) {
        return PaginaResposta.de(
                painel.conflitosPendentes(new PedidoPagina(pagina, tamanho)), ConflitoEmRevisaoResposta::de);
    }

    @Operation(
            operationId = "resolverConflito",
            summary = "Escolhe a fonte com o valor certo e tira o conflito da fila (ANALISTA e GESTOR)")
    @PostMapping("/conflitos/{id}/resolver")
    ConflitoEmRevisaoResposta resolver(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody ResolucaoDeConflitoRequisicao requisicao) {
        return ConflitoEmRevisaoResposta.de(painel.resolverConflito(usuario(jwt), id, requisicao.fonte()));
    }

    private static UUID usuario(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
