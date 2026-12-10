package br.com.gestaofutebol.verificacao.dominio;

/**
 * O que o fato afirma. A importação gera RESULTADO, CARTAO, PENALTI (T027) e ESCALACAO (T029); a extração de texto (T022) gera
 * LESAO_INFORMADA, SUSPENSAO, RETORNO, PROVAVEL_ESCALACAO e MUDANCA_TATICA.
 */
public enum TipoDeFato {
    RESULTADO,
    CARTAO,
    /** Cobrança de pênalti no jogo: cobrador, time, minuto e se converteu (T027). */
    PENALTI,
    /** Escalação que o time usou no jogo: formação, titulares, posições e banco (T029). */
    ESCALACAO,
    SUSPENSAO,
    LESAO_INFORMADA,
    RETORNO,
    PROVAVEL_ESCALACAO,
    MUDANCA_TATICA
}
