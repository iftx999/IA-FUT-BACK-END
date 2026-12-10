package br.com.gestaofutebol.elenco.adaptadores.web;

import br.com.gestaofutebol.elenco.aplicacao.ContratoServico;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Contrato em recurso próprio: nenhuma outra resposta da API carrega dados de contrato. */
@RestController
@RequestMapping("/api/v1/atletas/{atletaId}/contrato")
@Tag(name = "Elenco")
@PreAuthorize("hasRole('GESTOR')")
class ContratoController {

    private final ContratoServico contratos;

    ContratoController(ContratoServico contratos) {
        this.contratos = contratos;
    }

    @Operation(
            operationId = "obterContrato",
            summary = "Contrato do atleta (somente GESTOR). 404 se não houver contrato cadastrado.")
    @GetMapping
    ContratoResposta consultar(@PathVariable UUID atletaId) {
        return ContratoResposta.de(contratos.doAtleta(atletaId));
    }

    @Operation(operationId = "definirContrato", summary = "Cria ou altera o contrato do atleta (somente GESTOR)")
    @PutMapping
    ContratoResposta definir(@PathVariable UUID atletaId, @Valid @RequestBody ContratoRequisicao req) {
        return ContratoResposta.de(contratos.definir(atletaId, req.inicio(), req.fim()));
    }
}
