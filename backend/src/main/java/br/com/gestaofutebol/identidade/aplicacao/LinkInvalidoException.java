package br.com.gestaofutebol.identidade.aplicacao;

/** Link de convite ou de recuperação vencido, usado, substituído ou inexistente. A resposta é a mesma (HTTP 410). */
public class LinkInvalidoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public LinkInvalidoException() {
        super("Este link não vale mais. Peça um novo.");
    }
}
