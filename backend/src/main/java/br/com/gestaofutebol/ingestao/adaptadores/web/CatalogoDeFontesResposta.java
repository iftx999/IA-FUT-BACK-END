package br.com.gestaofutebol.ingestao.adaptadores.web;

import br.com.gestaofutebol.ingestao.aplicacao.FonteDadosServico.Catalogo;
import br.com.gestaofutebol.ingestao.dominio.ModoDeUso;
import br.com.gestaofutebol.ingestao.dominio.QuemAdicionaFontes;
import br.com.gestaofutebol.ingestao.dominio.TipoDeFonte;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;

/** Regra do clube para adicionar fontes, padrões por tipo e conectores instalados (T020). */
public record CatalogoDeFontesResposta(
        QuemAdicionaFontes quemAdiciona,

        @Schema(description = "O usuário atual pode adicionar fonte")
        boolean podeAdicionar,

        List<PadraoDoTipoResposta> tipos,
        List<ConectorResposta> conectores) {

    public record PadraoDoTipoResposta(
            TipoDeFonte tipo,
            BigDecimal pesoPadrao,
            ModoDeUso modoPadrao,

            @Schema(description = "A fonte nasce com o modo padrão, seja qual for o pedido (imprensa)")
            boolean modoFixoNaCriacao) {}

    public record ConectorResposta(
            String codigo,
            String descricao,
            boolean exigeUrl,
            @Schema(types = {"string", "null"}) String exemploDeUrl) {}

    static CatalogoDeFontesResposta de(Catalogo c) {
        return new CatalogoDeFontesResposta(
                c.quemAdiciona(),
                c.podeAdicionar(),
                c.tipos().stream()
                        .map(t -> new PadraoDoTipoResposta(
                                t.tipo(), t.pesoPadrao(), t.modoPadrao(), t.modoFixoNaCriacao()))
                        .toList(),
                c.conectores().stream()
                        .map(k -> new ConectorResposta(k.codigo(), k.descricao(), k.exigeUrl(), k.exemploDeUrl()))
                        .toList());
    }
}
