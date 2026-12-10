package br.com.gestaofutebol.clube.adaptadores.web;

import br.com.gestaofutebol.clube.aplicacao.ClubeServico.ClubeComTime;
import br.com.gestaofutebol.clube.dominio.CorHex;
import br.com.gestaofutebol.clube.dominio.Serie;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

public record ClubeResposta(
        UUID id,
        String nome,
        Serie serie,
        TimeResposta time,

        @Schema(
                types = {"string", "null"},
                description = "#RRGGBB; nula usa a identidade padrão do app")
        String corPrimaria,

        @Schema(
                types = {"string", "null"},
                description = "#RRGGBB; nula usa a derivada da primária")
        String corSecundaria,

        @Schema(
                types = {"string", "null"},
                format = "date-time",
                description = "Nulo sem escudo. Muda a cada troca (use para renovar o cache da imagem)")
        Instant escudoAtualizadoEm) {

    static ClubeResposta de(ClubeComTime c) {
        return new ClubeResposta(
                c.clube().id(),
                c.clube().nome(),
                c.clube().serie(),
                TimeResposta.de(c.time()),
                valor(c.clube().corPrimaria()),
                valor(c.clube().corSecundaria()),
                c.escudoAtualizadoEm().orElse(null));
    }

    private static String valor(CorHex cor) {
        return cor == null ? null : cor.valor();
    }
}
