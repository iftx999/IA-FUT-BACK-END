package br.com.gestaofutebol.ingestao.adaptadores.web;

import br.com.gestaofutebol.ingestao.dominio.FonteDados;
import br.com.gestaofutebol.ingestao.dominio.FontesDeDados.Inclusao;
import br.com.gestaofutebol.ingestao.dominio.ModoDeUso;
import br.com.gestaofutebol.ingestao.dominio.TipoDeFonte;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record FonteDadosResposta(
        UUID id,
        String nome,
        TipoDeFonte tipo,
        @Schema(types = {"string", "null"}) String url,
        String conector,
        BigDecimal pesoDeConfianca,
        ModoDeUso modoDeUso,
        boolean ativa,

        @Schema(
                description = "Horários de coleta em minutos antes do jogo, do mais cedo para o mais tarde; negativo é"
                        + " depois do início")
        List<Long> antecedenciasMin,

        @Schema(
                types = {"string", "null"},
                description = "Quem adicionou; nulo nas fontes anteriores ao catálogo (T020) ou criadas pelo sistema")
        String adicionadaPor,

        @Schema(
                types = {"string", "null"},
                format = "date-time",
                description = "Quando quem adicionou confirmou o direito de coletar")
        Instant adicionadaEm) {

    public static FonteDadosResposta de(FonteDados f) {
        return de(f, null);
    }

    public static FonteDadosResposta de(FonteDados f, Inclusao inclusao) {
        return new FonteDadosResposta(
                f.id(),
                f.nome(),
                f.tipo(),
                f.url(),
                f.conector(),
                f.pesoDeConfianca(),
                f.modoDeUso(),
                f.ativa(),
                f.antecedencias().stream().map(d -> d.toMinutes()).toList(),
                inclusao == null ? null : inclusao.usuario(),
                inclusao == null ? null : inclusao.em());
    }
}
