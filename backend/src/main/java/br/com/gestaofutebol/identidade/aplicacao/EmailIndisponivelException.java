package br.com.gestaofutebol.identidade.aplicacao;

/** O ambiente não tem servidor de e-mail, então não há como mandar o link (HTTP 503). */
public class EmailIndisponivelException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public EmailIndisponivelException() {
        super("O envio de e-mails não está configurado. Fale com quem administra o sistema.");
    }
}
