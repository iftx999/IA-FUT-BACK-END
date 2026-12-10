package br.com.gestaofutebol.identidade.aplicacao;

public class SenhaAtualIncorretaException extends IllegalArgumentException {

    private static final long serialVersionUID = 1L;

    public SenhaAtualIncorretaException() {
        super("A senha atual não confere.");
    }
}
