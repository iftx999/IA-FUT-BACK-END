package br.com.gestaofutebol.disciplina.adaptadores.web;

import br.com.gestaofutebol.compartilhado.adaptadores.web.PaginaResposta;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.disciplina.aplicacao.CartaoDetalhado;
import br.com.gestaofutebol.disciplina.aplicacao.DisciplinaServico;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Cartões e situação disciplinar: leitura para todos; lançamento e remoção para GESTOR e COMISSAO_TECNICA. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Disciplina")
class DisciplinaController {

    private final DisciplinaServico servico;

    DisciplinaController(DisciplinaServico servico) {
        this.servico = servico;
    }

    @Operation(
            operationId = "resumoDisciplinar",
            summary = "Pendurados, suspensos e cartões por atleta. Sem competição: as competições da temporada"
                    + " atual em diante.")
    @GetMapping("/disciplina")
    PaginaResposta<SituacaoDisciplinarResposta> resumo(
            @RequestParam(required = false) UUID competicaoId,
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "50") @Min(1) @Max(PedidoPagina.TAMANHO_MAXIMO) int tamanho) {
        return PaginaResposta.de(
                servico.resumo(Optional.ofNullable(competicaoId), new PedidoPagina(pagina, tamanho)),
                SituacaoDisciplinarResposta::de);
    }

    @Operation(operationId = "listarCartoesDaPartida", summary = "Cartões dos atletas do clube na partida")
    @GetMapping("/partidas/{partidaId}/cartoes")
    PaginaResposta<CartaoResposta> daPartida(
            @PathVariable UUID partidaId,
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "100") @Min(1) @Max(PedidoPagina.TAMANHO_MAXIMO) int tamanho) {
        return PaginaResposta.de(
                Pagina.de(servico.daPartida(partidaId), new PedidoPagina(pagina, tamanho)), CartaoResposta::de);
    }

    @Operation(operationId = "listarCartoesDoAtleta", summary = "Histórico de cartões do atleta, do mais recente")
    @GetMapping("/atletas/{atletaId}/cartoes")
    PaginaResposta<CartaoResposta> doAtleta(
            @PathVariable UUID atletaId,
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "20") @Min(1) @Max(PedidoPagina.TAMANHO_MAXIMO) int tamanho) {
        return PaginaResposta.de(
                Pagina.de(servico.doAtleta(atletaId), new PedidoPagina(pagina, tamanho)), CartaoResposta::de);
    }

    @Operation(
            operationId = "lancarCartao",
            summary = "Lança cartão (GESTOR ou COMISSAO_TECNICA) em partida do clube em andamento ou encerrada."
                    + " Dois amarelos na partida contam como expulsão.")
    @PostMapping("/partidas/{partidaId}/cartoes")
    @PreAuthorize("hasAnyRole('GESTOR', 'COMISSAO_TECNICA')")
    ResponseEntity<CartaoResposta> lancar(
            @Parameter(description = "Partida do clube") @PathVariable UUID partidaId,
            @Valid @RequestBody CartaoRequisicao req) {
        CartaoDetalhado criado = servico.lancar(partidaId, req.atletaId(), req.tipo(), req.minuto());
        return ResponseEntity.created(
                        URI.create("/api/v1/cartoes/" + criado.cartao().id()))
                .body(CartaoResposta.de(criado));
    }

    @Operation(operationId = "removerCartao", summary = "Remove cartão lançado por engano (GESTOR ou COMISSAO_TECNICA)")
    @DeleteMapping("/cartoes/{id}")
    @PreAuthorize("hasAnyRole('GESTOR', 'COMISSAO_TECNICA')")
    ResponseEntity<Void> remover(@PathVariable UUID id) {
        servico.remover(id);
        return ResponseEntity.noContent().build();
    }
}
