package br.com.gestaofutebol.importacao.adaptadores.web;

import br.com.gestaofutebol.importacao.aplicacao.RevisaoDeNomes;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Nome da fonte que o sistema não ligou sozinho, com as sugestões mais parecidas. */
public record NomeEmRevisaoResposta(
        UUID id,

        @Schema(allowableValues = {"COMPETICAO", "TIME", "ATLETA"})
        String tipo,

        UUID fonteId,
        String fonte,
        String idExterno,
        @Schema(types = {"string", "null"}) String nomeNaFonte,
        List<OpcaoDeLigacaoResposta> sugestoes,
        Instant criadaEm) {

    static NomeEmRevisaoResposta de(RevisaoDeNomes.Pendente p) {
        var e = p.equivalencia();
        return new NomeEmRevisaoResposta(
                e.id(),
                e.tipo().name(),
                e.fonteId(),
                p.fonte(),
                e.idExterno(),
                e.nomeNaFonte(),
                p.sugestoes().stream().map(OpcaoDeLigacaoResposta::de).toList(),
                e.criadaEm());
    }
}
