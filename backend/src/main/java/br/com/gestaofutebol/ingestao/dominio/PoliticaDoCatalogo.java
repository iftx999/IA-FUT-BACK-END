package br.com.gestaofutebol.ingestao.dominio;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * Padrões do catálogo de fontes (T020, docs/03-coleta-e-verificacao.md). O peso padrão por tipo vem de
 * configuração ({@code gf.fontes.peso-padrao}); o clube ajusta o peso de cada fonte. Imprensa sempre nasce
 * "só alertar", e fonte indicada pelo clube também, até alguém mudar: o que não é oficial não alimenta o
 * relatório sem uma decisão explícita.
 */
public final class PoliticaDoCatalogo {

    private final Map<TipoDeFonte, BigDecimal> pesos;

    public PoliticaDoCatalogo(Map<TipoDeFonte, BigDecimal> pesos) {
        Objects.requireNonNull(pesos, "pesos");
        var copia = new EnumMap<TipoDeFonte, BigDecimal>(TipoDeFonte.class);
        for (TipoDeFonte tipo : TipoDeFonte.values()) {
            BigDecimal peso = pesos.get(tipo);
            if (peso == null) {
                throw new IllegalArgumentException("peso padrão não configurado para " + tipo);
            }
            if (peso.compareTo(BigDecimal.ZERO) < 0 || peso.compareTo(BigDecimal.ONE) > 0) {
                throw new IllegalArgumentException("peso padrão de " + tipo + " fora de 0 a 1: " + peso);
            }
            copia.put(tipo, peso);
        }
        this.pesos = copia;
    }

    public BigDecimal pesoPadrao(TipoDeFonte tipo) {
        return pesos.get(Objects.requireNonNull(tipo, "tipo"));
    }

    /** Peso pedido, ou o padrão do tipo quando não informado. */
    public BigDecimal pesoInicial(TipoDeFonte tipo, BigDecimal pedido) {
        return pedido != null ? pedido : pesoPadrao(tipo);
    }

    public ModoDeUso modoPadrao(TipoDeFonte tipo) {
        return switch (Objects.requireNonNull(tipo, "tipo")) {
            case IMPRENSA, DEFINIDA_PELO_CLUBE -> ModoDeUso.SO_ALERTAR;
            case OFICIAL, API_ESPORTIVA, ESTATISTICA_ABERTA -> ModoDeUso.ALIMENTA_RELATORIO;
        };
    }

    /** Imprensa nasce "só alertar", mesmo se outro modo for pedido; os demais tipos aceitam o pedido. */
    public boolean modoFixoNaCriacao(TipoDeFonte tipo) {
        return tipo == TipoDeFonte.IMPRENSA;
    }

    public ModoDeUso modoInicial(TipoDeFonte tipo, ModoDeUso pedido) {
        if (modoFixoNaCriacao(tipo) || pedido == null) {
            return modoPadrao(tipo);
        }
        return pedido;
    }
}
