package br.com.gestaofutebol.ingestao.aplicacao;

import br.com.gestaofutebol.ingestao.dominio.PoliticaDoCatalogo;
import br.com.gestaofutebol.ingestao.dominio.TipoDeFonte;
import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Peso de confiança padrão por tipo de fonte (T020). Premissa em aberto até o clube decidir com o
 * analista: oficial 0,95, API esportiva 0,90, estatística aberta 0,60, imprensa 0,40 e indicada pelo
 * clube 0,50 (docs/03: alta, alta, média, média a baixa, definida pelo clube).
 */
@ConfigurationProperties("gf.fontes")
public record PropriedadesDoCatalogo(Map<TipoDeFonte, BigDecimal> pesoPadrao) {

    private static final Map<TipoDeFonte, BigDecimal> PREMISSA = Map.of(
            TipoDeFonte.OFICIAL, new BigDecimal("0.95"),
            TipoDeFonte.API_ESPORTIVA, new BigDecimal("0.90"),
            TipoDeFonte.ESTATISTICA_ABERTA, new BigDecimal("0.60"),
            TipoDeFonte.IMPRENSA, new BigDecimal("0.40"),
            TipoDeFonte.DEFINIDA_PELO_CLUBE, new BigDecimal("0.50"));

    public PropriedadesDoCatalogo {
        var completo = new EnumMap<TipoDeFonte, BigDecimal>(PREMISSA);
        if (pesoPadrao != null) {
            completo.putAll(pesoPadrao);
        }
        pesoPadrao = Map.copyOf(completo);
    }

    public PoliticaDoCatalogo politica() {
        return new PoliticaDoCatalogo(pesoPadrao);
    }
}
