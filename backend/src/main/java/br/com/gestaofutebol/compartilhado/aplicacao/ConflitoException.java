package br.com.gestaofutebol.compartilhado.aplicacao;

/** O pedido conflita com um dado que já existe (HTTP 409). A mensagem vai para o usuário. */
public class ConflitoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ConflitoException(String mensagem) {
        super(mensagem);
    }
}
