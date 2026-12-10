package br.com.gestaofutebol.tatica.adaptadores.web;

import br.com.gestaofutebol.tatica.dominio.Desenho;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

record EscalacaoRequisicao(
        @NotBlank @Size(max = 20) String formacao,

        @Schema(description = "11 atletas, na ordem das vagas da formação") @NotNull @Size(min = 11, max = 11)
        List<@NotNull UUID> titulares,

        @NotNull @Size(max = 30) List<@NotNull UUID> reservas,

        @Schema(description = "Vagas fora do lugar da formação; sem o campo, todas no lugar") @Valid @Size(max = 11)
        List<@NotNull PosicaoLivreDto> posicoes,

        @Schema(description = "Setas de movimentação, só de titulares") @Valid @Size(max = 100)
        List<@NotNull SetaDto> setas) {

    Desenho desenho() {
        return new Desenho(
                PosicaoLivreDto.paraDominio(posicoes == null ? List.of() : posicoes),
                setas == null
                        ? List.of()
                        : setas.stream().map(SetaDto::paraDominio).toList());
    }
}
