package br.com.gestaofutebol.calendario.adaptadores.web;

import br.com.gestaofutebol.calendario.aplicacao.ConferenciaDaTabelaServico.DivergenciaComCompeticao;
import br.com.gestaofutebol.calendario.dominio.ConferenciaDaTabela;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Diferença aberta entre a tabela calculada e a classificação oficial de uma fonte (T015). */
public record DivergenciaDeTabelaResposta(
        UUID id,
        UUID competicaoId,
        String competicao,

        @Schema(description = "Fonte da classificação oficial")
        String fonte,

        Instant detectadaEm,
        List<DiferencaResposta> diferencas) {

    /** Um time que diverge; o lado em que ele não aparece vem nulo. */
    public record DiferencaResposta(
            UUID timeId,
            String time,
            @Schema(types = {"integer", "null"}) Integer posicaoCalculada,
            @Schema(types = {"integer", "null"}) Integer pontosCalculados,
            @Schema(types = {"integer", "null"}) Integer jogosCalculados,
            @Schema(types = {"integer", "null"}) Integer posicaoOficial,
            @Schema(types = {"integer", "null"}) Integer pontosOficiais,
            @Schema(types = {"integer", "null"}) Integer jogosOficiais) {

        static DiferencaResposta de(ConferenciaDaTabela.Diferenca d) {
            return new DiferencaResposta(
                    d.timeId(),
                    d.time(),
                    d.posicaoCalculada(),
                    d.pontosCalculados(),
                    d.jogosCalculados(),
                    d.posicaoOficial(),
                    d.pontosOficiais(),
                    d.jogosOficiais());
        }
    }

    static DivergenciaDeTabelaResposta de(DivergenciaComCompeticao c) {
        var d = c.divergencia();
        return new DivergenciaDeTabelaResposta(
                d.id(),
                d.competicaoId(),
                c.competicao(),
                d.fonte(),
                d.detectadaEm(),
                d.diferencas().stream().map(DiferencaResposta::de).toList());
    }
}
