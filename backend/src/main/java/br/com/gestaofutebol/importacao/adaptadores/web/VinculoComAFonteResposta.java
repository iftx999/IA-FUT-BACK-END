package br.com.gestaofutebol.importacao.adaptadores.web;

import br.com.gestaofutebol.importacao.aplicacao.ClubePelaFonte.Vinculo;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** {@code equipeId} nulo: o clube ainda não foi vinculado a nenhuma equipe da fonte. */
public record VinculoComAFonteResposta(
        @Schema(types = {"string", "null"}) String equipeId,
        @Schema(types = {"string", "null"}) String equipe,
        List<CompeticaoVinculadaResposta> competicoes) {

    public record CompeticaoVinculadaResposta(UUID competicaoId, String nome, int temporada, UUID fonteId) {}

    static VinculoComAFonteResposta de(Optional<Vinculo> vinculo) {
        return vinculo.map(v -> new VinculoComAFonteResposta(
                        v.equipeId(),
                        v.equipe(),
                        v.competicoes().stream()
                                .map(c -> new CompeticaoVinculadaResposta(
                                        c.competicaoId(), c.nome(), c.temporada(), c.fonteId()))
                                .toList()))
                .orElse(new VinculoComAFonteResposta(null, null, List.of()));
    }
}
