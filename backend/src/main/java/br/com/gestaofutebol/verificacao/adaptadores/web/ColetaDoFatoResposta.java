package br.com.gestaofutebol.verificacao.adaptadores.web;

import br.com.gestaofutebol.ingestao.dominio.ColetaBruta;
import br.com.gestaofutebol.ingestao.dominio.StatusDaColeta;
import br.com.gestaofutebol.verificacao.dominio.UrlPublica;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/** Coleta que trouxe o fato. Só metadados: o conteúdo bruto não sai pela API. */
public record ColetaDoFatoResposta(
        UUID id,
        StatusDaColeta status,
        Instant iniciadaEm,
        @Schema(types = {"string", "null"}) Instant concluidaEm,
        @Schema(types = {"string", "null"}) String tipoDeConteudo,
        @Schema(types = {"string", "null"}) String url,

        @Schema(
                types = {"string", "null"},
                description = "SHA-256 do conteúdo bruto")
        String hashDoConteudo) {

    static ColetaDoFatoResposta de(ColetaBruta c) {
        return new ColetaDoFatoResposta(
                c.id(),
                c.status(),
                c.iniciadaEm(),
                c.concluidaEm(),
                c.tipoDeConteudo(),
                UrlPublica.de(c.urlDeOrigem()).orElse(null),
                c.hashDoConteudo());
    }
}
