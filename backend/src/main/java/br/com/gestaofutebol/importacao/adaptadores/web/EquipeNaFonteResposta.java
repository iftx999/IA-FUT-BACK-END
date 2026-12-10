package br.com.gestaofutebol.importacao.adaptadores.web;

import br.com.gestaofutebol.importacao.dominio.CatalogoDaFonte.EquipeNaFonte;
import io.swagger.v3.oas.annotations.media.Schema;

public record EquipeNaFonteResposta(
        String id,
        String nome,
        @Schema(types = {"string", "null"}) String pais) {

    static EquipeNaFonteResposta de(EquipeNaFonte e) {
        return new EquipeNaFonteResposta(e.id(), e.nome(), e.pais());
    }
}
