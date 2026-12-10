package br.com.gestaofutebol.verificacao.dominio;

/** O que aconteceu com o fato (T023). */
public enum EventoDoHistorico {
    /** Primeira vez que a fonte trouxe o fato. */
    REGISTRADO,
    /** Coleta nova da mesma fonte mudou o valor. */
    ATUALIZADO,
    /** A verificação cruzada mudou a confiança ou a situação. */
    REAVALIADO,
    /** A fonte foi desativada ou reativada. */
    FONTE
}
