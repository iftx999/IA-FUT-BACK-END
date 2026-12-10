package br.com.gestaofutebol.adversario.adaptadores.web;

import br.com.gestaofutebol.adversario.aplicacao.DescarteDeSugestaoServico.Descarte;
import br.com.gestaofutebol.adversario.dominio.MotivoDoDescarte;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/** Sugestões do cruzamento descartadas nesta versão do relatório (T030). */
record DescartesResposta(List<DescarteResposta> descartes) {

    static DescartesResposta de(List<Descarte> lista) {
        return new DescartesResposta(lista.stream()
                .map(d -> new DescarteResposta(d.afirmacao(), d.motivo(), d.por(), d.em()))
                .toList());
    }

    record DescarteResposta(
            @Schema(description = "Posição da sugestão na seção do cruzamento, a partir de 0")
            int afirmacao,

            MotivoDoDescarte motivo,
            String descartadaPor,
            Instant descartadaEm) {}
}
