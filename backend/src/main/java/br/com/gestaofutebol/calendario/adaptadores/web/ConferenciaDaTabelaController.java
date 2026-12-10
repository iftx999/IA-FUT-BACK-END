package br.com.gestaofutebol.calendario.adaptadores.web;

import br.com.gestaofutebol.calendario.aplicacao.ConferenciaDaTabelaServico;
import br.com.gestaofutebol.compartilhado.adaptadores.web.PaginaResposta;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Conferência da tabela calculada com a classificação oficial (T015). */
@RestController
@RequestMapping("/api/v1/divergencias-de-tabela")
@Tag(name = "Classificação")
@Validated
class ConferenciaDaTabelaController {

    private final ConferenciaDaTabelaServico servico;

    ConferenciaDaTabelaController(ConferenciaDaTabelaServico servico) {
        this.servico = servico;
    }

    @Operation(
            operationId = "listarDivergenciasDeTabela",
            summary = "Diferenças abertas entre a tabela calculada e a classificação oficial (ANALISTA e GESTOR)")
    @GetMapping
    PaginaResposta<DivergenciaDeTabelaResposta> listar(
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "20") @Min(1) @Max(PedidoPagina.TAMANHO_MAXIMO) int tamanho) {
        return PaginaResposta.de(servico.abertas(new PedidoPagina(pagina, tamanho)), DivergenciaDeTabelaResposta::de);
    }
}
