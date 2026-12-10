package br.com.gestaofutebol.calendario.adaptadores.web;

import br.com.gestaofutebol.calendario.aplicacao.PartidaDetalhada;
import br.com.gestaofutebol.calendario.aplicacao.PartidaServico;
import br.com.gestaofutebol.calendario.dominio.FiltroDePartidas.Periodo;
import br.com.gestaofutebol.compartilhado.adaptadores.web.PaginaResposta;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Partidas e calendário: leitura para todos; lançamento e resultado para GESTOR e COMISSAO_TECNICA. */
@RestController
@RequestMapping("/api/v1/partidas")
@Tag(name = "Calendário")
class PartidaController {

    private final PartidaServico servico;

    PartidaController(PartidaServico servico) {
        this.servico = servico;
    }

    @Operation(
            operationId = "listarPartidas",
            summary = "Calendário. PROXIMAS: não encerradas, da mais próxima. PASSADAS: encerradas, da mais recente.")
    @GetMapping
    PaginaResposta<PartidaResposta> listar(
            @RequestParam(required = false) UUID competicaoId,
            @RequestParam(defaultValue = "PROXIMAS") Periodo periodo,
            @Parameter(description = "true (padrão): só jogos do clube; false: todos os jogos lançados")
                    @RequestParam(defaultValue = "true")
                    boolean apenasDoClube,
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "20") @Min(1) @Max(PedidoPagina.TAMANHO_MAXIMO) int tamanho) {
        return PaginaResposta.de(
                servico.listar(
                        Optional.ofNullable(competicaoId), periodo, apenasDoClube, new PedidoPagina(pagina, tamanho)),
                PartidaResposta::de);
    }

    @Operation(operationId = "obterPartida", summary = "Detalhe da partida")
    @GetMapping("/{id}")
    PartidaResposta porId(@PathVariable UUID id) {
        return PartidaResposta.de(servico.porId(id));
    }

    @Operation(
            operationId = "lancarPartida",
            summary = "Lança partida AGENDADA (GESTOR ou COMISSAO_TECNICA). A rodada é criada se ainda não existir.")
    @PostMapping
    @PreAuthorize("hasAnyRole('GESTOR', 'COMISSAO_TECNICA')")
    ResponseEntity<PartidaResposta> lancar(@Valid @RequestBody PartidaRequisicao req) {
        PartidaDetalhada criada = servico.lancar(req.paraDados());
        return ResponseEntity.created(
                        URI.create("/api/v1/partidas/" + criada.partida().id()))
                .body(PartidaResposta.de(criada));
    }

    @Operation(
            operationId = "atualizarPartida",
            summary = "Edita data, rodada e times (GESTOR ou COMISSAO_TECNICA). A competição não muda.")
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('GESTOR', 'COMISSAO_TECNICA')")
    PartidaResposta atualizar(@PathVariable UUID id, @Valid @RequestBody PartidaRequisicao req) {
        return PartidaResposta.de(servico.atualizar(id, req.paraDados()));
    }

    @Operation(
            operationId = "registrarResultado",
            summary =
                    "Situação e placar (GESTOR ou COMISSAO_TECNICA). O primeiro encerramento publica PartidaEncerrada.")
    @PutMapping("/{id}/resultado")
    @PreAuthorize("hasAnyRole('GESTOR', 'COMISSAO_TECNICA')")
    PartidaResposta registrarResultado(@PathVariable UUID id, @Valid @RequestBody ResultadoRequisicao req) {
        return PartidaResposta.de(servico.registrarResultado(id, req.situacao(), req.placar()));
    }
}
