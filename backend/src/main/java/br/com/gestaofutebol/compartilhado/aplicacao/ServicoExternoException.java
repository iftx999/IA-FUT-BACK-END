package br.com.gestaofutebol.compartilhado.aplicacao;

/**
 * Uma fonte externa consultada na hora (não pela coleta) recusou ou não respondeu (HTTP 502). A mensagem
 * vai para o usuário: nunca ponha credencial nela.
 */
public class ServicoExternoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ServicoExternoException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
