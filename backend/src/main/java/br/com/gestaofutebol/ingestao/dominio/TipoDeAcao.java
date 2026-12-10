package br.com.gestaofutebol.ingestao.dominio;

/** Ações do analista ou do gestor sobre a coleta, guardadas no histórico (T019). */
public enum TipoDeAcao {
    REEXECUTAR_COLETA,
    PAUSAR_FONTE,
    ATIVAR_FONTE,
    LIGAR_NOME,
    IGNORAR_NOME,
    RESOLVER_CONFLITO
}
