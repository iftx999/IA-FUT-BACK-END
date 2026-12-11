package br.com.gestaofutebol.privacidade.adaptadores.web;

import br.com.gestaofutebol.compartilhado.adaptadores.web.PaginaResposta;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.privacidade.aplicacao.CopiaDosDadosServico;
import br.com.gestaofutebol.privacidade.aplicacao.PedidosDoTitularServico;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Dados pessoais do atleta: cópia e pedidos (T040, {@code docs/15-dados-pessoais.md}). */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Privacidade")
class PrivacidadeController {

    private final CopiaDosDadosServico copias;
    private final PedidosDoTitularServico pedidos;

    PrivacidadeController(CopiaDosDadosServico copias, PedidosDoTitularServico pedidos) {
        this.copias = copias;
        this.pedidos = pedidos;
    }

    @Operation(
            operationId = "obterCopiaDosDados",
            summary = "Tudo o que o clube guarda sobre o atleta, sem a parte clínica (somente GESTOR)",
            description = "A parte clínica sai por listarLesoesDoAtleta, com perfil MEDICO e auditoria.")
    @GetMapping("/atletas/{atletaId}/dados-pessoais")
    @PreAuthorize("hasRole('GESTOR')")
    ResponseEntity<CopiaDosDadosResposta> copia(@PathVariable UUID atletaId) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(CopiaDosDadosResposta.de(copias.doAtleta(atletaId)));
    }

    @Operation(
            operationId = "listarPedidosDoTitular",
            summary = "Pedidos dos atletas sobre os próprios dados (GESTOR e MEDICO)",
            description = "Abertos pelo prazo mais próximo; concluídos, do mais recente.")
    @GetMapping("/pedidos-do-titular")
    @PreAuthorize("hasAnyRole('GESTOR', 'MEDICO')")
    PaginaResposta<PedidoDoTitularResposta> listar(
            @Parameter(description = "true (padrão) para abertos, false para concluídos")
                    @RequestParam(defaultValue = "true")
                    boolean abertos,
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "20") @Min(1) @Max(PedidoPagina.TAMANHO_MAXIMO) int tamanho) {
        return PaginaResposta.de(
                pedidos.listar(abertos, new PedidoPagina(pagina, tamanho)), PedidoDoTitularResposta::de);
    }

    @Operation(
            operationId = "registrarPedidoDoTitular",
            summary = "Registra um pedido do atleta, com o prazo contado da data em que chegou (somente GESTOR)")
    @PostMapping("/atletas/{atletaId}/pedidos-do-titular")
    @PreAuthorize("hasRole('GESTOR')")
    @ResponseStatus(HttpStatus.CREATED)
    PedidoDoTitularResposta registrar(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID atletaId,
            @Valid @RequestBody RegistrarPedidoRequisicao req) {
        return PedidoDoTitularResposta.de(
                pedidos.registrar(autor(jwt), atletaId, req.tipo(), req.detalhe(), req.recebidoEm()));
    }

    @Operation(
            operationId = "concluirPedidoDoTitular",
            summary = "Registra a resposta dada ao atleta (somente GESTOR). Concluído, o pedido não muda mais.")
    @PostMapping("/pedidos-do-titular/{id}/conclusao")
    @PreAuthorize("hasRole('GESTOR')")
    PedidoDoTitularResposta concluir(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @Valid @RequestBody ConcluirPedidoRequisicao req) {
        return PedidoDoTitularResposta.de(pedidos.concluir(autor(jwt), id, req.situacao(), req.resposta()));
    }

    private static UUID autor(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
