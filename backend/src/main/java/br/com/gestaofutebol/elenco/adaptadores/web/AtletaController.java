package br.com.gestaofutebol.elenco.adaptadores.web;

import br.com.gestaofutebol.compartilhado.adaptadores.web.PaginaResposta;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.elenco.aplicacao.AtletaComStatus;
import br.com.gestaofutebol.elenco.aplicacao.ElencoServico;
import br.com.gestaofutebol.elenco.dominio.FiltroDeAtletas;
import br.com.gestaofutebol.elenco.dominio.Posicao;
import br.com.gestaofutebol.elenco.dominio.StatusAtleta;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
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

/** Elenco: leitura para todos os perfis, alterações só para GESTOR. */
@RestController
@RequestMapping("/api/v1/atletas")
@Tag(name = "Elenco")
class AtletaController {

    private final ElencoServico elenco;

    AtletaController(ElencoServico elenco) {
        this.elenco = elenco;
    }

    @Operation(operationId = "listarAtletas", summary = "Lista o elenco com filtros e paginação (ordem alfabética)")
    @GetMapping
    PaginaResposta<AtletaResposta> listar(
            @Parameter(description = "Trecho do nome, sem diferenciar acento nem maiúsculas")
                    @RequestParam(required = false)
                    @Size(max = 120)
                    String nome,
            @RequestParam(required = false) Posicao posicao,
            @RequestParam(required = false) StatusAtleta status,
            @Parameter(description = "true (padrão) para ativos, false para inativos")
                    @RequestParam(defaultValue = "true")
                    boolean ativo,
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "20") @Min(1) @Max(PedidoPagina.TAMANHO_MAXIMO) int tamanho) {
        var filtro = new FiltroDeAtletas(
                Optional.ofNullable(nome), Optional.ofNullable(posicao), Optional.ofNullable(status), ativo);
        return PaginaResposta.de(elenco.listar(filtro, new PedidoPagina(pagina, tamanho)), AtletaResposta::de);
    }

    @Operation(operationId = "obterAtleta", summary = "Detalhe do atleta")
    @GetMapping("/{id}")
    AtletaResposta porId(@PathVariable UUID id) {
        return AtletaResposta.de(elenco.porId(id));
    }

    @Operation(
            operationId = "cadastrarAtleta",
            summary = "Cadastra atleta (somente GESTOR). Nasce ativo e com status derivado.")
    @PostMapping
    @PreAuthorize("hasRole('GESTOR')")
    ResponseEntity<AtletaResposta> cadastrar(@Valid @RequestBody AtletaRequisicao req) {
        AtletaComStatus criado = elenco.cadastrar(req.nome(), req.posicao(), req.dataNascimento());
        return ResponseEntity.created(
                        URI.create("/api/v1/atletas/" + criado.atleta().id()))
                .body(AtletaResposta.de(criado));
    }

    @Operation(operationId = "atualizarAtleta", summary = "Edita nome, posição e data de nascimento (somente GESTOR)")
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('GESTOR')")
    AtletaResposta atualizar(@PathVariable UUID id, @Valid @RequestBody AtletaRequisicao req) {
        return AtletaResposta.de(elenco.atualizar(id, req.nome(), req.posicao(), req.dataNascimento()));
    }

    @Operation(
            operationId = "inativarAtleta",
            summary = "Inativa o atleta (exclusão lógica, mantém o histórico). Somente GESTOR.")
    @PostMapping("/{id}/inativar")
    @PreAuthorize("hasRole('GESTOR')")
    AtletaResposta inativar(@PathVariable UUID id) {
        return AtletaResposta.de(elenco.inativar(id));
    }

    @Operation(operationId = "reativarAtleta", summary = "Reativa um atleta inativo. Somente GESTOR.")
    @PostMapping("/{id}/reativar")
    @PreAuthorize("hasRole('GESTOR')")
    AtletaResposta reativar(@PathVariable UUID id) {
        return AtletaResposta.de(elenco.reativar(id));
    }
}
