package br.com.gestaofutebol.medico.adaptadores.web;

import br.com.gestaofutebol.elenco.adaptadores.web.AtletaResumoResposta;
import br.com.gestaofutebol.medico.aplicacao.LesaoDetalhada;
import br.com.gestaofutebol.medico.dominio.SituacaoLesao;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Detalhe clínico. Só sai pelos endpoints do perfil MEDICO, e cada leitura é auditada. */
public record LesaoResposta(
        UUID id,
        AtletaResumoResposta atleta,
        String tipo,
        LocalDate data,

        @Schema(
                types = {"string", "null"},
                format = "date",
                description = "Nulo sem estimativa")
        LocalDate previsaoRetorno,

        SituacaoLesao situacao,

        @Schema(
                types = {"string", "null"},
                format = "date",
                description = "Data da alta; nulo antes de LIBERADA")
        LocalDate liberadaEm,

        List<TratamentoResposta> tratamentos) {

    static LesaoResposta de(LesaoDetalhada d) {
        var l = d.lesao();
        return new LesaoResposta(
                l.id(),
                AtletaResumoResposta.de(d.atleta()),
                l.tipo(),
                l.data(),
                l.previsaoRetorno(),
                l.situacao(),
                l.liberadaEm(),
                d.tratamentos().stream().map(TratamentoResposta::de).toList());
    }
}
