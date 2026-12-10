package br.com.gestaofutebol.ingestao.adaptadores.web;

import br.com.gestaofutebol.ingestao.dominio.ConflitoEmRevisao;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ConflitoEmRevisaoResposta(
        UUID id,
        UUID partidaId,
        @Schema(types = {"string", "null"}) String partida,
        String dado,
        List<ValorResposta> valores,
        ConflitoEmRevisao.Situacao situacao,
        Instant ocorridoEm,
        @Schema(types = {"string", "null"}) String valorEscolhido,
        @Schema(types = {"string", "null"}) Instant resolvidoEm) {

    public record ValorResposta(String fonte, String valor) {}

    static ConflitoEmRevisaoResposta de(ConflitoEmRevisao c) {
        return new ConflitoEmRevisaoResposta(
                c.id(),
                c.partidaId(),
                c.partida(),
                c.dado(),
                c.valores().stream()
                        .map(v -> new ValorResposta(v.fonte(), v.valor()))
                        .toList(),
                c.situacao(),
                c.ocorridoEm(),
                c.valorEscolhido(),
                c.resolvidoEm());
    }
}
