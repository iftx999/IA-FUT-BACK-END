package br.com.gestaofutebol.calendario.adaptadores.web;

import br.com.gestaofutebol.calendario.dominio.CriterioDeDesempate;
import br.com.gestaofutebol.calendario.dominio.RegrasDaClassificacao;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record RegrasDaClassificacaoResposta(
        @Schema(description = "Ordem vigente, depois dos pontos")
        List<CriterioResposta> criterios,

        List<ZonaResposta> zonas,

        @Schema(description = "Todos os critérios que podem ser usados")
        List<CriterioResposta> disponiveis,

        @Schema(description = "Ordem padrão da configuração")
        List<CriterioDeDesempate> padrao) {

    static RegrasDaClassificacaoResposta de(
            RegrasDaClassificacao r, List<CriterioDeDesempate> disponiveis, List<CriterioDeDesempate> padrao) {
        return new RegrasDaClassificacaoResposta(
                r.criterios().stream().map(CriterioResposta::de).toList(),
                ClassificacaoResposta.zonas(r.zonas()),
                disponiveis.stream().map(CriterioResposta::de).toList(),
                padrao);
    }
}
