package br.com.gestaofutebol.ingestao.dominio;

/** Estado da fonte no painel do analista (T019). */
public enum StatusDaFonte {
    /** Ativa e a última coleta terminada deu certo (ou ainda não coletou). */
    ATIVA,
    /** Ativa, mas a última coleta terminada falhou. */
    COM_FALHA,
    /** Pausada: o agendador não coleta. */
    DESATIVADA
}
