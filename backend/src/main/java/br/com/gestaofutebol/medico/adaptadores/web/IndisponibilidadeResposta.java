package br.com.gestaofutebol.medico.adaptadores.web;

import br.com.gestaofutebol.elenco.adaptadores.web.AtletaResumoResposta;
import br.com.gestaofutebol.medico.aplicacao.AtletaIndisponivel;
import br.com.gestaofutebol.medico.dominio.SituacaoLesao;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

/** O que todos os perfis veem de um atleta fora por lesão. Sem tipo nem tratamento. */
public record IndisponibilidadeResposta(
        AtletaResumoResposta atleta,

        @Schema(allowableValues = {"LESIONADO", "EM_RETORNO"})
        String status,

        @Schema(
                types = {"string", "null"},
                format = "date",
                description = "Nula sem estimativa do departamento médico")
        LocalDate previsaoRetorno) {

    static IndisponibilidadeResposta de(AtletaIndisponivel a) {
        var i = a.indisponibilidade();
        return new IndisponibilidadeResposta(
                AtletaResumoResposta.de(a.atleta()),
                i.situacao() == SituacaoLesao.ATIVA ? "LESIONADO" : "EM_RETORNO",
                i.previsaoRetorno());
    }
}
