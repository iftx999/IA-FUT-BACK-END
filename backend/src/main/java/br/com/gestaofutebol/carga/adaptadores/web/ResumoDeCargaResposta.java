package br.com.gestaofutebol.carga.adaptadores.web;

import br.com.gestaofutebol.carga.aplicacao.PainelDeCargaServico.ResumoDoAtleta;
import br.com.gestaofutebol.elenco.dominio.Posicao;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Carga e jogos de um atleta no período. Só partidas encerradas com escalação contam. */
public record ResumoDeCargaResposta(
        UUID atletaId,
        String nome,
        Posicao posicao,
        int sessoes,
        int minutosDeTreino,
        BigDecimal cargaTotal,
        int jogos,
        int minutosJogados,

        @Schema(description = "Partidas seguidas do clube, da mais recente para trás, em que o atleta jogou")
        int jogosEmSequencia,

        @Schema(types = {"string", "null"}) LocalDate ultimoJogo,
        @Schema(types = {"integer", "null"}) Long diasDesdeUltimoJogo,

        @Schema(
                types = {"integer", "null"},
                description = "Menor intervalo entre dois jogos seguidos do atleta")
        Long menorIntervaloDias) {

    static ResumoDeCargaResposta de(ResumoDoAtleta r) {
        return new ResumoDeCargaResposta(
                r.atleta().id(),
                r.atleta().nome(),
                Posicao.valueOf(r.atleta().posicao()),
                r.sessoes(),
                r.minutosDeTreino(),
                r.cargaTotal(),
                r.jogos().jogos(),
                r.jogos().minutos(),
                r.jogos().jogosEmSequencia(),
                r.jogos().ultimoJogo(),
                r.jogos().diasDesdeUltimoJogo(),
                r.jogos().menorIntervaloDias());
    }
}
