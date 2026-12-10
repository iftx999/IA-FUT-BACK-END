package br.com.gestaofutebol.calendario.adaptadores.web;

import br.com.gestaofutebol.calendario.aplicacao.ClassificacaoServico;
import br.com.gestaofutebol.calendario.dominio.Classificacao.Mando;
import br.com.gestaofutebol.calendario.dominio.ZonaDaTabela;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/competicoes/{competicaoId}")
@Tag(name = "Classificação")
class ClassificacaoController {

    private final ClassificacaoServico servico;

    ClassificacaoController(ClassificacaoServico servico) {
        this.servico = servico;
    }

    @Operation(
            operationId = "obterClassificacao",
            summary = "Tabela de pontos corridos calculada das partidas encerradas, geral, como mandante ou como"
                    + " visitante, até uma rodada")
    @GetMapping("/classificacao")
    ClassificacaoResposta classificacao(
            @PathVariable UUID competicaoId,
            @RequestParam(defaultValue = "GERAL") Mando mando,
            @RequestParam(required = false) @Min(1) @Max(1000) Integer ateRodada) {
        return ClassificacaoResposta.de(servico.tabela(competicaoId, mando, Optional.ofNullable(ateRodada)));
    }

    @Operation(operationId = "obterChaves", summary = "Chaves de uma competição de mata-mata, por fase")
    @GetMapping("/chaves")
    ChavesResposta chaves(@PathVariable UUID competicaoId) {
        return ChavesResposta.de(servico.chaves(competicaoId));
    }

    @Operation(operationId = "obterDesempenhoDoTime", summary = "Jogos de um time na competição (ficha do time)")
    @GetMapping("/times/{timeId}")
    DesempenhoDoTimeResposta desempenho(@PathVariable UUID competicaoId, @PathVariable UUID timeId) {
        return DesempenhoDoTimeResposta.de(servico.desempenho(competicaoId, timeId));
    }

    @Operation(
            operationId = "obterRegrasDaClassificacao",
            summary = "Ordem dos critérios de desempate e zonas da tabela da competição")
    @GetMapping("/regras-classificacao")
    RegrasDaClassificacaoResposta regras(@PathVariable UUID competicaoId) {
        return RegrasDaClassificacaoResposta.de(
                servico.regras(competicaoId), servico.criteriosDisponiveis(), servico.criteriosPadrao());
    }

    @Operation(
            operationId = "salvarRegrasDaClassificacao",
            summary = "Muda a ordem dos critérios de desempate e as zonas da tabela (GESTOR e comissão técnica)")
    @PutMapping("/regras-classificacao")
    @PreAuthorize("hasAnyRole('GESTOR', 'COMISSAO_TECNICA')")
    RegrasDaClassificacaoResposta salvarRegras(
            @PathVariable UUID competicaoId, @Valid @RequestBody RegrasDaClassificacaoRequisicao requisicao) {
        return RegrasDaClassificacaoResposta.de(
                servico.salvarRegras(
                        competicaoId,
                        requisicao.criterios(),
                        requisicao.zonas().stream()
                                .map(z -> new ZonaDaTabela(z.inicio(), z.fim(), z.nome(), z.cor()))
                                .toList()),
                servico.criteriosDisponiveis(),
                servico.criteriosPadrao());
    }
}
