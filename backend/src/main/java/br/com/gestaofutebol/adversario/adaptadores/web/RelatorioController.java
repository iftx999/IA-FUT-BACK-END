package br.com.gestaofutebol.adversario.adaptadores.web;

import br.com.gestaofutebol.adversario.aplicacao.AcessoAoRelatorioServico;
import br.com.gestaofutebol.adversario.aplicacao.DescarteDeSugestaoServico;
import br.com.gestaofutebol.adversario.aplicacao.RelatorioDoAdversarioServico;
import br.com.gestaofutebol.compartilhado.adaptadores.web.PaginaResposta;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Relatório do adversário (T025): texto do LLM sobre o dossiê, validado, com selo e fonte por afirmação. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Adversário")
@Validated
class RelatorioController {

    private static final String LEITURA = " (GESTOR, COMISSAO_TECNICA, ANALISTA e os perfis que o clube liberar)";

    private final RelatorioDoAdversarioServico servico;
    private final AcessoAoRelatorioServico acesso;
    private final DescarteDeSugestaoServico descartes;

    RelatorioController(
            RelatorioDoAdversarioServico servico,
            AcessoAoRelatorioServico acesso,
            DescarteDeSugestaoServico descartes) {
        this.servico = servico;
        this.acesso = acesso;
        this.descartes = descartes;
    }

    @Operation(
            operationId = "gerarRelatorioDoAdversario",
            summary = "Gera um dossiê novo, redige o relatório com a IA, valida e publica como nova versão."
                    + " 502 se o texto não passar na validação (nada é publicado)."
                    + " (GESTOR, COMISSAO_TECNICA e ANALISTA)")
    @PostMapping("/partidas/{partidaId}/relatorios")
    ResponseEntity<RelatorioDoAdversarioResposta> gerar(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID partidaId) {
        var gerado = servico.gerar(partidaId, UUID.fromString(jwt.getSubject()));
        return ResponseEntity.created(URI.create("/api/v1/relatorios/" + gerado.id()))
                .body(RelatorioDoAdversarioResposta.de(gerado));
    }

    @Operation(
            operationId = "listarRelatoriosDoAdversario",
            summary = "Versões do relatório da partida, da mais nova" + LEITURA)
    @GetMapping("/partidas/{partidaId}/relatorios")
    PaginaResposta<VersaoDoRelatorioResposta> versoes(
            @PathVariable UUID partidaId,
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "20") @Min(1) @Max(PedidoPagina.TAMANHO_MAXIMO) int tamanho) {
        return PaginaResposta.de(
                servico.versoes(partidaId, new PedidoPagina(pagina, tamanho)), VersaoDoRelatorioResposta::de);
    }

    @Operation(
            operationId = "obterRelatorioDoAdversario",
            summary = "Uma versão do relatório, com o selo e os itens citados de cada afirmação" + LEITURA)
    @GetMapping("/relatorios/{id}")
    RelatorioDoAdversarioResposta obter(@PathVariable UUID id) {
        return RelatorioDoAdversarioResposta.de(servico.porId(id));
    }

    @Operation(
            operationId = "obterFontesDoRelatorio",
            summary = "De onde vêm as afirmações da versão: fatos (fonte, URL pública, selo de hoje), partidas e"
                    + " atletas do clube citados pelos itens" + LEITURA)
    @GetMapping("/relatorios/{id}/fontes")
    FontesDoRelatorioResposta fontes(@PathVariable UUID id) {
        return FontesDoRelatorioResposta.de(servico.fontes(id));
    }

    @Operation(
            operationId = "compararRelatorios",
            summary = "O que mudou entre a versão e outra da mesma partida (padrão: a anterior)."
                    + " Compara os itens do dossiê, não o texto do LLM" + LEITURA)
    @GetMapping("/relatorios/{id}/mudancas")
    ComparacaoDeRelatoriosResposta comparar(@PathVariable UUID id, @RequestParam(required = false) UUID com) {
        return ComparacaoDeRelatoriosResposta.de(servico.comparar(id, Optional.ofNullable(com)));
    }

    @Operation(
            operationId = "listarSugestoesDescartadas",
            summary = "Sugestões do cruzamento que a comissão descartou, nesta versão" + LEITURA)
    @GetMapping("/relatorios/{id}/descartes")
    DescartesResposta descartes(@PathVariable UUID id) {
        return DescartesResposta.de(descartes.doRelatorio(id));
    }

    @Operation(
            operationId = "descartarSugestao",
            summary = "Descarta uma sugestão do cruzamento, com o motivo. Vale nas outras versões da partida enquanto"
                    + " os dados que a sustentam forem os mesmos (GESTOR e COMISSAO_TECNICA)")
    @PutMapping("/relatorios/{id}/descartes/{afirmacao}")
    DescartesResposta descartar(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @PathVariable @Min(0) int afirmacao,
            @Valid @RequestBody DescarteRequisicao requisicao) {
        return DescartesResposta.de(
                descartes.descartar(id, afirmacao, requisicao.motivo(), UUID.fromString(jwt.getSubject())));
    }

    @Operation(
            operationId = "restaurarSugestao",
            summary = "Desfaz o descarte; o registro continua guardado (GESTOR e COMISSAO_TECNICA)")
    @DeleteMapping("/relatorios/{id}/descartes/{afirmacao}")
    DescartesResposta restaurar(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @PathVariable @Min(0) int afirmacao) {
        return DescartesResposta.de(descartes.restaurar(id, afirmacao, UUID.fromString(jwt.getSubject())));
    }

    @Operation(operationId = "obterAcessoAoRelatorio", summary = "Quem lê o relatório do adversário no clube (GESTOR)")
    @GetMapping("/relatorios/acesso")
    AcessoAoRelatorioResposta obterAcesso() {
        return AcessoAoRelatorioResposta.de(acesso.obter());
    }

    @Operation(
            operationId = "alterarAcessoAoRelatorio",
            summary = "Libera outros perfis para ler o relatório; gestor, comissão técnica e analista leem sempre"
                    + " (GESTOR)")
    @PutMapping("/relatorios/acesso")
    AcessoAoRelatorioResposta alterarAcesso(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AcessoAoRelatorioRequisicao requisicao) {
        return AcessoAoRelatorioResposta.de(
                acesso.alterar(requisicao.perfisLiberados(), UUID.fromString(jwt.getSubject())));
    }
}
