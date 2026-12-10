package br.com.gestaofutebol.calendario.adaptadores.web;

import br.com.gestaofutebol.calendario.aplicacao.ExplicacaoDoCenarioServico;
import br.com.gestaofutebol.calendario.dominio.TextoDoCenario;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public record ExplicacaoDoCenarioResposta(
        List<ParagrafoDaExplicacaoResposta> paragrafos, String modelo, String versaoPrompt) {

    public record ParagrafoDaExplicacaoResposta(
            String texto,

            @Schema(description = "Frases do cálculo em que o parágrafo se apoia")
            List<String> baseadoEm) {}

    static ExplicacaoDoCenarioResposta de(ExplicacaoDoCenarioServico.Explicacao e) {
        Map<String, String> itens =
                e.itens().stream().collect(Collectors.toMap(TextoDoCenario.Item::id, TextoDoCenario.Item::descricao));
        return new ExplicacaoDoCenarioResposta(
                e.redigida().paragrafos().stream()
                        .map(p -> new ParagrafoDaExplicacaoResposta(
                                p.texto(),
                                p.citacoes().stream().distinct().map(itens::get).toList()))
                        .toList(),
                e.redigida().modelo(),
                e.redigida().versaoPrompt());
    }
}
