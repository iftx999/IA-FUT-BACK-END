package br.com.gestaofutebol.elenco.dominio;

/**
 * Status do atleta. Sempre derivado (ver {@link CalculadoraDeStatus}), nunca digitado. PENDURADO é um
 * alerta: o atleta continua apto para jogar.
 */
public enum StatusAtleta {
    APTO,
    LESIONADO,
    SUSPENSO,
    PENDURADO,
    EM_RETORNO
}
