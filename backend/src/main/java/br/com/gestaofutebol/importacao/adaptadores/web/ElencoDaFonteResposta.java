package br.com.gestaofutebol.importacao.adaptadores.web;

import br.com.gestaofutebol.importacao.aplicacao.ElencoPelaFonte.ElencoSugerido;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** Elenco atual da equipe vinculada, como sugestão ao gestor (T036). */
public record ElencoDaFonteResposta(
        String equipeId,
        String equipe,

        @Schema(description = "Temporada de onde vêm as datas de nascimento")
        int temporada,

        List<AtletaDaFonteResposta> atletas,

        @Schema(
                types = {"string", "null"},
                description = "Por que faltam datas de nascimento (ex.: limite do plano da fonte)")
        String aviso) {

    static ElencoDaFonteResposta de(ElencoSugerido e) {
        return new ElencoDaFonteResposta(
                e.equipeId(),
                e.equipe(),
                e.temporada(),
                e.atletas().stream().map(AtletaDaFonteResposta::de).toList(),
                e.aviso());
    }
}
