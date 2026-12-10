package br.com.gestaofutebol.importacao.adaptadores.web;

import br.com.gestaofutebol.importacao.dominio.CatalogoDaFonte.CampeonatoNaFonte;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

public record CampeonatoNaFonteResposta(
        String id,
        String nome,
        @Schema(types = {"string", "null"}) String pais,

        @Schema(
                types = {"string", "null"},
                format = "date")
        LocalDate inicio,

        @Schema(
                types = {"string", "null"},
                format = "date")
        LocalDate fim,

        @Schema(description = "O sistema consegue importar (rodadas numeradas, pontos corridos)")
        boolean importavel,

        @Schema(
                types = {"string", "null"},
                description = "Por que não é importável")
        String motivo) {

    static CampeonatoNaFonteResposta de(CampeonatoNaFonte c) {
        return new CampeonatoNaFonteResposta(
                c.id(), c.nome(), c.pais(), c.inicio(), c.fim(), c.importavel(), c.motivo());
    }
}
