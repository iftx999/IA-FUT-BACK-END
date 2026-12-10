package br.com.gestaofutebol.disciplina.adaptadores.web;

import br.com.gestaofutebol.calendario.adaptadores.web.PartidaResposta;
import br.com.gestaofutebol.disciplina.aplicacao.CartaoDetalhado;
import br.com.gestaofutebol.disciplina.dominio.TipoCartao;
import br.com.gestaofutebol.elenco.adaptadores.web.AtletaResumoResposta;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

public record CartaoResposta(
        UUID id,
        TipoCartao tipo,

        @Schema(
                types = {"integer", "null"},
                description = "Nulo quando o minuto não foi informado")
        Integer minuto,

        AtletaResumoResposta atleta,
        PartidaResposta partida) {

    static CartaoResposta de(CartaoDetalhado d) {
        return new CartaoResposta(
                d.cartao().id(),
                d.cartao().tipo(),
                d.cartao().minuto(),
                AtletaResumoResposta.de(d.atleta()),
                PartidaResposta.de(d.partida()));
    }
}
