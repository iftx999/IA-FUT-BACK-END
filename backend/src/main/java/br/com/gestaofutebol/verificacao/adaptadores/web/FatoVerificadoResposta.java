package br.com.gestaofutebol.verificacao.adaptadores.web;

import br.com.gestaofutebol.verificacao.dominio.FatoVerificado;
import br.com.gestaofutebol.verificacao.dominio.NivelDeConfianca;
import br.com.gestaofutebol.verificacao.dominio.SeloDoRelatorio;
import br.com.gestaofutebol.verificacao.dominio.SituacaoDoFato;
import br.com.gestaofutebol.verificacao.dominio.TipoDeFato;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Fato com origem e confiança, para o analista. A URL já vem sem query string nem credenciais. */
public record FatoVerificadoResposta(
        UUID id,
        TipoDeFato tipo,
        NivelDeConfianca confianca,
        String descricao,

        @Schema(description = "Dado estruturado como a fonte informou")
        Map<String, String> valor,

        @Schema(description = "Id do item na fonte") String chaveExterna,
        FonteDoFatoResposta fonte,
        @Schema(types = {"string", "null"}) String url,
        Instant coletadoEm,

        @Schema(description = "Coleta mais recente que trouxe o fato")
        UUID coletaId,

        @Schema(
                types = {"string", "null"},
                format = "uuid")
        UUID partidaId,

        @Schema(
                types = {"string", "null"},
                format = "uuid",
                description = "Partida ou cartão do sistema")
        UUID entidadeId,

        List<TimeDoFatoResposta> times,
        Instant registradoEm,
        Instant atualizadoEm,

        @Schema(description = "Diante das outras fontes sobre o mesmo assunto")
        SituacaoDoFato situacao,

        @Schema(description = "Origens independentes que sustentam o mesmo dado")
        int fontesIndependentes,

        @Schema(description = "Peso da fonte usado no último cálculo")
        BigDecimal pesoDaFonte,

        @Schema(description = "A fonte foi desativada: o fato precisa ser reavaliado")
        boolean reavaliar,

        @Schema(description = "Selo para o relatório") SeloDoRelatorio selo) {

    public record TimeDoFatoResposta(UUID id, String nome) {}

    static FatoVerificadoResposta de(FatoVerificado f) {
        var times = new ArrayList<TimeDoFatoResposta>();
        for (int i = 0; i < f.times().size(); i++) {
            String nome = i < f.nomesDosTimes().size() ? f.nomesDosTimes().get(i) : "";
            times.add(new TimeDoFatoResposta(f.times().get(i), nome));
        }
        return new FatoVerificadoResposta(
                f.id(),
                f.tipo(),
                f.confianca(),
                f.descricao(),
                f.valor(),
                f.chaveExterna(),
                new FonteDoFatoResposta(
                        f.origem().fonteId(), f.origem().fonte(), f.origem().tipoDaFonte()),
                f.origem().url(),
                f.origem().coletadoEm(),
                f.origem().coletaId(),
                f.partidaId(),
                f.entidadeId(),
                times,
                f.registradoEm(),
                f.atualizadoEm(),
                f.situacao(),
                f.fontesIndependentes(),
                f.pesoDaFonte(),
                f.reavaliar(),
                SeloDoRelatorio.de(f.confianca(), f.situacao()));
    }
}
