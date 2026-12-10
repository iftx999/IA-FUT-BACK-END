package br.com.gestaofutebol.importacao.dominio;

public enum SituacaoDaEquivalencia {
    /** Ligada a uma entidade interna (automática ou pelo analista). */
    LIGADA,
    /** Na fila de revisão: nenhum candidato seguro. Nada da fonte que dependa dela é importado. */
    PENDENTE,
    /** O analista decidiu que não corresponde a nada no sistema. */
    IGNORADA
}
