package br.com.gestaofutebol.importacao.adaptadores.web;

import br.com.gestaofutebol.importacao.dominio.Equivalencia;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/** Como o nome ficou depois da decisão do analista. */
public record ResolucaoDeNomeResposta(
        UUID id,
        @Schema(allowableValues = {"LIGADA", "IGNORADA"}) String situacao,
        @Schema(types = {"string", "null"}) UUID entidadeId,
        long pendentesRestantes) {

    static ResolucaoDeNomeResposta de(Equivalencia e, long restantes) {
        return new ResolucaoDeNomeResposta(e.id(), e.situacao().name(), e.entidadeId(), restantes);
    }
}
