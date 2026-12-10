package br.com.gestaofutebol.elenco.dominio;

/**
 * Resumo médico que entra no status do atleta. Só isto sai do módulo medico: nunca o tipo da lesão
 * nem o tratamento (ver ADR 0006).
 */
public enum CondicaoMedica {
    DISPONIVEL,
    EM_RETORNO,
    LESIONADO
}
