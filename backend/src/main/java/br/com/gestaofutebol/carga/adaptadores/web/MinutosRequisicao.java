package br.com.gestaofutebol.carga.adaptadores.web;

import br.com.gestaofutebol.carga.dominio.Minutagem;
import br.com.gestaofutebol.carga.dominio.Substituicao;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record MinutosRequisicao(
        @NotNull @Min(1) @Max(Minutagem.DURACAO_MAXIMA) Integer duracaoMin,
        @NotNull @Size(max = 20) List<@Valid @NotNull SubstituicaoNaPartidaRequisicao> substituicoes) {

    public record SubstituicaoNaPartidaRequisicao(
            @NotNull @Min(0) @Max(Minutagem.DURACAO_MAXIMA) Integer minuto,
            @NotNull UUID saiId,
            @NotNull UUID entraId) {}

    List<Substituicao> paraDominio() {
        return substituicoes.stream()
                .map(s -> new Substituicao(s.minuto(), s.saiId(), s.entraId()))
                .toList();
    }
}
