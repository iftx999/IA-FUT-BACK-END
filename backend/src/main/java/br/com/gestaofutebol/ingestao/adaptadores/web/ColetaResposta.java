package br.com.gestaofutebol.ingestao.adaptadores.web;

import br.com.gestaofutebol.ingestao.dominio.ColetaBruta;
import br.com.gestaofutebol.ingestao.dominio.StatusDaColeta;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/** Metadados da coleta. O conteúdo bruto não sai pela API. */
public record ColetaResposta(
        UUID id,
        UUID fonteId,
        UUID partidaId,
        long antecedenciaMin,
        StatusDaColeta status,
        int tentativas,
        Instant iniciadaEm,
        @Schema(types = {"string", "null"}) Instant concluidaEm,
        @Schema(types = {"string", "null"}) String tipoDeConteudo,
        @Schema(types = {"string", "null"}) String urlDeOrigem,

        @Schema(
                types = {"string", "null"},
                description = "SHA-256 do conteúdo bruto")
        String hashDoConteudo,

        @Schema(types = {"string", "null"}) String erro,

        @Schema(
                types = {"string", "null"},
                format = "uuid",
                description = "Coleta original, quando esta foi reexecutada à mão")
        UUID reexecucaoDe) {

    public static ColetaResposta de(ColetaBruta c) {
        return new ColetaResposta(
                c.id(),
                c.fonteId(),
                c.partidaId(),
                c.antecedencia().toMinutes(),
                c.status(),
                c.tentativas(),
                c.iniciadaEm(),
                c.concluidaEm(),
                c.tipoDeConteudo(),
                c.urlDeOrigem(),
                c.hashDoConteudo(),
                c.erro(),
                c.reexecucaoDe());
    }
}
