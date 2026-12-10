package br.com.gestaofutebol.tatica.adaptadores.web;

import br.com.gestaofutebol.tatica.dominio.Desenho;
import br.com.gestaofutebol.tatica.dominio.Ponto;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Posição livre de uma vaga. Usada na entrada e na saída: não tem dado do atleta. */
@Schema(name = "PosicaoLivre")
public record PosicaoLivreDto(
        @Schema(description = "Índice da vaga na formação") @NotNull @Min(0) @Max(10)
        Integer vaga,

        @Schema(description = "Da lateral esquerda (0) à direita (100), em % do campo")
        @NotNull
        @DecimalMin("0")
        @DecimalMax("100")
        Double x,

        @Schema(description = "Do próprio gol (0) ao gol adversário (100), em % do campo")
        @NotNull
        @DecimalMin("0")
        @DecimalMax("100")
        Double y) {

    static List<PosicaoLivreDto> de(Desenho desenho) {
        return desenho.posicoes().entrySet().stream()
                .map(e -> new PosicaoLivreDto(
                        e.getKey(), e.getValue().x(), e.getValue().y()))
                .toList();
    }

    static Map<Integer, Ponto> paraDominio(List<PosicaoLivreDto> posicoes) {
        Map<Integer, Ponto> porVaga = new HashMap<>();
        for (PosicaoLivreDto p : posicoes) {
            if (porVaga.put(p.vaga(), new Ponto(p.x(), p.y())) != null) {
                throw new IllegalArgumentException("duas posições para a mesma vaga");
            }
        }
        return porVaga;
    }
}
