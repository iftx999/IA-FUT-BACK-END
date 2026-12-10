package br.com.gestaofutebol.ingestao.dominio;

public enum StatusDaColeta {
    /** Reservada e em execução (ou interrompida no meio, se ficar assim). */
    EM_ANDAMENTO,
    CONCLUIDA,
    FALHOU
}
