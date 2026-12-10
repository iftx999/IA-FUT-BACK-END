package br.com.gestaofutebol.ingestao.adaptadores.web;

import br.com.gestaofutebol.ingestao.dominio.SaudeDaFonte;
import br.com.gestaofutebol.ingestao.dominio.StatusDaFonte;
import br.com.gestaofutebol.ingestao.dominio.TipoDeFonte;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/** Uma fonte no painel de saúde (T019). "Recentes" = coletas da janela do painel (padrão 7 dias). */
public record SaudeDaFonteResposta(
        UUID id,
        String nome,
        TipoDeFonte tipo,
        String conector,
        StatusDaFonte status,
        @Schema(types = {"string", "null"}) Instant ultimaComSucesso,
        @Schema(types = {"string", "null"}) Instant ultimaColeta,

        @Schema(
                types = {"string", "null"},
                description = "Erro da última coleta, se ela falhou")
        String ultimoErro,

        @Schema(types = {"string", "null"}) Instant proximaColeta,
        int coletasRecentes,
        int falhasRecentes,

        @Schema(
                types = {"number", "null"},
                description = "Falhas sobre coletas recentes, de 0 a 1")
        Double taxaDeFalha,

        @Schema(
                types = {"integer", "null"},
                format = "int64")
        Long tempoMedioMs,

        long bytesRecentes,
        @Schema(description = "Dias da janela recente") long janelaDias) {

    public static SaudeDaFonteResposta de(SaudeDaFonte s, long janelaDias) {
        var e = s.estatisticas();
        return new SaudeDaFonteResposta(
                s.fonte().id(),
                s.fonte().nome(),
                s.fonte().tipo(),
                s.fonte().conector(),
                s.status(),
                e.ultimaComSucesso(),
                e.ultimaTerminada(),
                e.ultimoErro(),
                s.proximaColeta(),
                e.recentes(),
                e.falhasRecentes(),
                s.taxaDeFalha().orElse(null),
                e.tempoMedioMs(),
                e.bytesRecentes(),
                janelaDias);
    }
}
