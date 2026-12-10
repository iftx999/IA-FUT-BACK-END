package br.com.gestaofutebol.tatica.adaptadores.web;

import br.com.gestaofutebol.tatica.dominio.Ponto;
import br.com.gestaofutebol.tatica.dominio.Seta;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** Seta de movimentação: sai de onde o atleta está e vai até (x, y). Usada na entrada e na saída. */
@Schema(name = "Seta")
public record SetaDto(
        @NotNull UUID atletaId,
        @NotNull Seta.Funcao funcao,

        @Schema(description = "Destino, da lateral esquerda (0) à direita (100), em % do campo")
        @NotNull
        @DecimalMin("0")
        @DecimalMax("100")
        Double x,

        @Schema(description = "Destino, do próprio gol (0) ao gol adversário (100), em % do campo")
        @NotNull
        @DecimalMin("0")
        @DecimalMax("100")
        Double y) {

    static SetaDto de(Seta s) {
        return new SetaDto(
                s.atletaId(), s.funcao(), s.destino().x(), s.destino().y());
    }

    Seta paraDominio() {
        return new Seta(atletaId, funcao, new Ponto(x, y));
    }
}
