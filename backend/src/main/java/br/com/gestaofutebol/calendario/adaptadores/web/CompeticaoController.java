package br.com.gestaofutebol.calendario.adaptadores.web;

import br.com.gestaofutebol.calendario.aplicacao.CompeticaoServico;
import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.compartilhado.adaptadores.web.PaginaResposta;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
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

/** Competições do clube: leitura para todos; cadastro e edição para GESTOR e COMISSAO_TECNICA. */
@RestController
@RequestMapping("/api/v1/competicoes")
@Tag(name = "Calendário")
class CompeticaoController {

    private final CompeticaoServico servico;

    CompeticaoController(CompeticaoServico servico) {
        this.servico = servico;
    }

    @Operation(operationId = "listarCompeticoes", summary = "Competições do clube, da temporada mais recente")
    @GetMapping
    PaginaResposta<CompeticaoResposta> listar(
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "50") @Min(1) @Max(PedidoPagina.TAMANHO_MAXIMO) int tamanho) {
        return PaginaResposta.de(servico.listar(new PedidoPagina(pagina, tamanho)), CompeticaoResposta::de);
    }

    @Operation(operationId = "obterCompeticao", summary = "Detalhe da competição")
    @GetMapping("/{id}")
    CompeticaoResposta porId(@PathVariable UUID id) {
        return CompeticaoResposta.de(servico.porId(id));
    }

    @Operation(
            operationId = "cadastrarCompeticao",
            summary = "Cadastra competição (GESTOR ou COMISSAO_TECNICA). Mesmo nome na mesma temporada devolve 409.")
    @PostMapping
    @PreAuthorize("hasAnyRole('GESTOR', 'COMISSAO_TECNICA')")
    ResponseEntity<CompeticaoResposta> cadastrar(@Valid @RequestBody CompeticaoRequisicao req) {
        Competicao criada = servico.cadastrar(req.nome(), req.serie(), req.temporada(), req.tipo(), req.regulamento());
        return ResponseEntity.created(URI.create("/api/v1/competicoes/" + criada.id()))
                .body(CompeticaoResposta.de(criada));
    }

    @Operation(operationId = "atualizarCompeticao", summary = "Edita a competição (GESTOR ou COMISSAO_TECNICA)")
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('GESTOR', 'COMISSAO_TECNICA')")
    CompeticaoResposta atualizar(@PathVariable UUID id, @Valid @RequestBody CompeticaoRequisicao req) {
        return CompeticaoResposta.de(
                servico.atualizar(id, req.nome(), req.serie(), req.temporada(), req.tipo(), req.regulamento()));
    }
}
