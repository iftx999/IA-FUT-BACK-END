package br.com.gestaofutebol.calendario.adaptadores.web;

import br.com.gestaofutebol.calendario.aplicacao.CenarioServico;
import br.com.gestaofutebol.calendario.aplicacao.ExplicacaoDoCenarioServico;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/competicoes/{competicaoId}/cenario")
@Tag(name = "Classificação")
class CenarioController {

    private final CenarioServico cenarios;
    private final ExplicacaoDoCenarioServico explicacoes;

    CenarioController(CenarioServico cenarios, ExplicacaoDoCenarioServico explicacoes) {
        this.cenarios = cenarios;
        this.explicacoes = explicacoes;
    }

    @Operation(
            operationId = "obterCenarioDaTabela",
            summary = "Posição final que ainda cabe para o clube, situação de cada zona e efeito dos próximos jogos."
                    + " Só certezas matemáticas, sem probabilidade")
    @GetMapping
    CenarioDaTabelaResposta cenario(
            @PathVariable UUID competicaoId, @RequestParam(defaultValue = "false") boolean calendarioConferido) {
        return CenarioDaTabelaResposta.de(cenarios.cenario(competicaoId, calendarioConferido));
    }

    @Operation(
            operationId = "explicarCenarioDaTabela",
            summary = "Explica o cenário em linguagem simples. O texto só traz números do cálculo")
    @PostMapping("/explicacao")
    @PreAuthorize("hasAnyRole('GESTOR', 'COMISSAO_TECNICA', 'ANALISTA')")
    ExplicacaoDoCenarioResposta explicar(
            @PathVariable UUID competicaoId, @RequestParam(defaultValue = "false") boolean calendarioConferido) {
        return ExplicacaoDoCenarioResposta.de(explicacoes.explicar(competicaoId, calendarioConferido));
    }
}
