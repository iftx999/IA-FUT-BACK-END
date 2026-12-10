package br.com.gestaofutebol.adversario.adaptadores.web;

import br.com.gestaofutebol.adversario.aplicacao.RelatorioDoAdversarioServico.FontesDoRelatorio;
import br.com.gestaofutebol.ingestao.dominio.TipoDeFonte;
import br.com.gestaofutebol.verificacao.dominio.FatoVerificado;
import br.com.gestaofutebol.verificacao.dominio.SeloDoRelatorio;
import br.com.gestaofutebol.verificacao.dominio.TipoDeFato;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * De onde vêm as afirmações de uma versão do relatório (T028), pelo id de cada origem dos itens. A URL é a
 * pública da fonte (sem query nem credenciais). Do atleta do clube, só o nome: o status é o registro do
 * clube, sem dado clínico.
 */
record FontesDoRelatorioResposta(
        List<FatoDeOrigemResposta> fatos,
        List<PartidaDeOrigemResposta> partidas,
        List<AtletaDeOrigemResposta> atletas) {

    record FatoDeOrigemResposta(
            UUID id,
            TipoDeFato tipo,
            String descricao,
            String fonte,
            TipoDeFonte tipoDaFonte,
            @Schema(types = {"string", "null"}) String url,
            Instant coletadoEm,

            @Schema(description = "Selo do fato hoje (pode ter mudado depois da versão)")
            SeloDoRelatorio selo,

            String rotuloDoSelo) {

        static FatoDeOrigemResposta de(FatoVerificado f) {
            SeloDoRelatorio selo = SeloDoRelatorio.de(f.confianca(), f.situacao());
            return new FatoDeOrigemResposta(
                    f.id(),
                    f.tipo(),
                    f.descricao(),
                    f.origem().fonte(),
                    f.origem().tipoDaFonte(),
                    f.origem().url(),
                    f.origem().coletadoEm(),
                    selo,
                    selo.rotulo());
        }
    }

    record PartidaDeOrigemResposta(
            UUID id,
            Instant dataHora,
            String mandante,
            String visitante,
            @Schema(types = {"integer", "null"}) Integer golsMandante,
            @Schema(types = {"integer", "null"}) Integer golsVisitante,

            @Schema(description = "Placar lançado à mão pelo clube (sem fonte externa)")
            boolean resultadoManual) {}

    record AtletaDeOrigemResposta(UUID id, String nome) {}

    static FontesDoRelatorioResposta de(FontesDoRelatorio f) {
        return new FontesDoRelatorioResposta(
                f.fatos().stream().map(FatoDeOrigemResposta::de).toList(),
                f.partidas().stream()
                        .map(p -> new PartidaDeOrigemResposta(
                                p.id(),
                                p.dataHora(),
                                f.nomesDosTimes().getOrDefault(p.mandanteId(), ""),
                                f.nomesDosTimes().getOrDefault(p.visitanteId(), ""),
                                p.placar() == null ? null : p.placar().golsMandante(),
                                p.placar() == null ? null : p.placar().golsVisitante(),
                                p.resultadoManual()))
                        .toList(),
                f.atletas().stream()
                        .map(a -> new AtletaDeOrigemResposta(a.id(), a.nome()))
                        .toList());
    }
}
