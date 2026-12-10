package br.com.gestaofutebol.identidade.aplicacao;

/** Login recusado. A mensagem é a mesma para e-mail inexistente, senha errada ou usuário inativo. */
public class CredenciaisInvalidasException extends RuntimeException {

    public CredenciaisInvalidasException() {
        super("E-mail ou senha inválidos.");
    }
}
