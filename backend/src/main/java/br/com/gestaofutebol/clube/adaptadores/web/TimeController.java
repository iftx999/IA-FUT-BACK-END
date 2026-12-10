package br.com.gestaofutebol.clube.adaptadores.web;

import br.com.gestaofutebol.clube.aplicacao.TimeServico;
import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.compartilhado.adaptadores.web.PaginaResposta;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Times globais (já vêm os da Série A e B). Leitura para todos; cadastro para GESTOR e COMISSAO_TECNICA. */
@RestController
@RequestMapping("/api/v1/times")
@Tag(name = "Times")
class TimeController {

    private final TimeServico servico;

    TimeController(TimeServico servico) {
        this.servico = servico;
    }

    record TimeRequisicao(
            @NotBlank @Size(max = Time.TAMANHO_MAXIMO_NOME) String nome,
            @NotBlank @Size(max = Time.TAMANHO_MAXIMO_SIGLA) String sigla) {}

    @Operation(
            operationId = "buscarTimes",
            summary = "Busca times pelo nome (sem diferenciar acento), em ordem alfabética")
    @GetMapping
    PaginaResposta<TimeResposta> buscar(
            @Parameter(description = "Trecho do nome") @RequestParam(required = false) @Size(max = 120) String nome,
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "20") @Min(1) @Max(PedidoPagina.TAMANHO_MAXIMO) int tamanho) {
        return PaginaResposta.de(servico.buscar(nome, new PedidoPagina(pagina, tamanho)), TimeResposta::de);
    }

    @Operation(
            operationId = "cadastrarTime",
            summary = "Cadastra um time adversário (GESTOR ou COMISSAO_TECNICA). Nome repetido devolve 409.")
    @PostMapping
    @PreAuthorize("hasAnyRole('GESTOR', 'COMISSAO_TECNICA')")
    ResponseEntity<TimeResposta> cadastrar(@Valid @RequestBody TimeRequisicao req) {
        Time criado = servico.cadastrar(req.nome(), req.sigla());
        return ResponseEntity.created(URI.create("/api/v1/times/" + criado.id()))
                .body(TimeResposta.de(criado));
    }
}
