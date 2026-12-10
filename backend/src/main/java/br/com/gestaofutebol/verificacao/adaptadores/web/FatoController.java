package br.com.gestaofutebol.verificacao.adaptadores.web;

import br.com.gestaofutebol.compartilhado.adaptadores.web.PaginaResposta;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.verificacao.aplicacao.ConsultaDeFatos;
import br.com.gestaofutebol.verificacao.aplicacao.OrigensDosDados;
import br.com.gestaofutebol.verificacao.dominio.NivelDeConfianca;
import br.com.gestaofutebol.verificacao.dominio.SituacaoDoFato;
import br.com.gestaofutebol.verificacao.dominio.TipoDeFato;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Fatos verificados (T014): consulta do analista e selo de origem para as telas. */
@RestController
@RequestMapping("/api/v1/fatos")
@Tag(name = "Fatos verificados")
@Validated
class FatoController {

    private final ConsultaDeFatos consulta;
    private final OrigensDosDados origens;

    FatoController(ConsultaDeFatos consulta, OrigensDosDados origens) {
        this.consulta = consulta;
        this.origens = origens;
    }

    @Operation(
            operationId = "listarFatos",
            summary = "Fatos por tipo, time, confiança e período da coleta, do mais recente (ANALISTA e GESTOR)")
    @GetMapping
    PaginaResposta<FatoVerificadoResposta> listar(
            @RequestParam(required = false) TipoDeFato tipo,
            @RequestParam(required = false) UUID timeId,
            @RequestParam(required = false) NivelDeConfianca confianca,
            @RequestParam(required = false) SituacaoDoFato situacao,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "20") @Min(1) @Max(PedidoPagina.TAMANHO_MAXIMO) int tamanho) {
        return PaginaResposta.de(
                consulta.buscar(tipo, timeId, confianca, situacao, de, ate, new PedidoPagina(pagina, tamanho)),
                FatoVerificadoResposta::de);
    }

    @Operation(operationId = "obterFato", summary = "O fato e as coletas que o trouxeram (ANALISTA e GESTOR)")
    @GetMapping("/{id}")
    FatoDetalheResposta obter(@PathVariable UUID id) {
        return FatoDetalheResposta.de(consulta.detalhe(id));
    }

    @Operation(
            operationId = "listarOrigensDosDados",
            summary = "Selo de origem das partidas e cartões que vieram de fonte externa (todos os perfis)")
    @GetMapping("/origens")
    List<OrigemDeDadoResposta> origens(
            @RequestParam("item") @Size(min = 1, max = OrigensDosDados.MAXIMO_DE_ITENS) List<UUID> itens) {
        return origens.de(itens).stream().map(OrigemDeDadoResposta::de).toList();
    }
}
