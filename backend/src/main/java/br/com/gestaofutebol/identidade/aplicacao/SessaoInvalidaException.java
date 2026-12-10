package br.com.gestaofutebol.identidade.aplicacao;

/** Token de renovação ausente, desconhecido, expirado ou revogado. */
public class SessaoInvalidaException extends RuntimeException {

    public SessaoInvalidaException() {
        super("Sessão inválida ou expirada. Entre novamente.");
    }
}
