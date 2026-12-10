package br.com.gestaofutebol.tatica.adaptadores.web;

import br.com.gestaofutebol.tatica.dominio.Vaga;
import io.swagger.v3.oas.annotations.media.Schema;

public record VagaResposta(
        String rotulo,

        @Schema(description = "Da lateral esquerda (0) à direita (100), em % do campo")
        double x,

        @Schema(description = "Do próprio gol (0) ao gol adversário (100), em % do campo")
        double y) {

    static VagaResposta de(Vaga v) {
        return new VagaResposta(v.rotulo(), v.x(), v.y());
    }
}
