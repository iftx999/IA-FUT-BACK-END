package br.com.gestaofutebol.importacao.adaptadores.web;

import br.com.gestaofutebol.importacao.aplicacao.RevisaoDeNomes;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/** O que a importação fez com uma coleta. */
public record ImportacaoDeColetaResposta(
        UUID coletaId,
        UUID fonteId,
        String fonte,

        @Schema(allowableValues = {"COMPLETA", "COM_PENDENCIAS", "INVALIDA"})
        String situacao,

        int partidasImportadas,
        int partidasPendentes,
        int cartoesImportados,
        int cartoesPendentes,
        int cartoesRecusados,
        @Schema(types = {"string", "null"}) String erro,
        Instant processadaEm) {

    static ImportacaoDeColetaResposta de(RevisaoDeNomes.Importacao i) {
        var r = i.resultado();
        return new ImportacaoDeColetaResposta(
                r.coletaId(),
                r.fonteId(),
                i.fonte(),
                r.situacao().name(),
                r.partidasImportadas(),
                r.partidasPendentes(),
                r.cartoesImportados(),
                r.cartoesPendentes(),
                r.cartoesRecusados(),
                r.erro(),
                r.processadaEm());
    }
}
