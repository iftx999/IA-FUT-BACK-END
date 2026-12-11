package br.com.gestaofutebol.privacidade.adaptadores.web;

import br.com.gestaofutebol.privacidade.aplicacao.CopiaDosDadosServico.Copia;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

record CopiaDosDadosResposta(
        UUID atletaId,
        String atletaNome,
        Instant geradaEm,
        List<SecaoDeDadosResposta> secoes,

        @Schema(description = "O que fala do atleta e não vem nesta cópia, com o motivo.")
        List<String> foraDaCopia) {

    static CopiaDosDadosResposta de(Copia copia) {
        return new CopiaDosDadosResposta(
                copia.atleta().id(),
                copia.atleta().nome(),
                copia.geradaEm(),
                copia.secoes().stream().map(SecaoDeDadosResposta::de).toList(),
                copia.foraDaCopia());
    }
}
