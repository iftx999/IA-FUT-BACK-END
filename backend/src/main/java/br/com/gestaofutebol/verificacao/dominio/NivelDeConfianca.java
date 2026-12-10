package br.com.gestaofutebol.verificacao.dominio;

/**
 * Nível de confiança de um fato (docs/03-coleta-e-verificacao.md). Na fase 2 só existem OFICIAL e
 * RUMOR; CONFIRMADO_POR_VARIAS vem da verificação cruzada (fase 3).
 */
public enum NivelDeConfianca {
    OFICIAL,
    CONFIRMADO_POR_VARIAS,
    RUMOR
}
