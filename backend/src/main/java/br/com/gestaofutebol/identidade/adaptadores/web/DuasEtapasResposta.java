package br.com.gestaofutebol.identidade.adaptadores.web;

import br.com.gestaofutebol.identidade.aplicacao.SegundoFatorServico.Estado;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

public record DuasEtapasResposta(
        @Schema(description = "Falso quando o sistema não tem a chave configurada.")
        boolean disponivel,

        @Schema(description = "O perfil da pessoa exige a verificação.")
        boolean obrigatorio,

        @Schema(nullable = true, description = "Nulo se não está ativa.")
        Instant ativadoEm,

        int codigosRestantes) {

    static DuasEtapasResposta de(Estado e) {
        return new DuasEtapasResposta(e.disponivel(), e.obrigatorio(), e.ativadoEm(), e.codigosRestantes());
    }
}
