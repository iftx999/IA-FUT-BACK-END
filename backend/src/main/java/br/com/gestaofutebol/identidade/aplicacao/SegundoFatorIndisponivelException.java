package br.com.gestaofutebol.identidade.aplicacao;

/** Falta a chave que cifra os segredos (HTTP 503). */
public class SegundoFatorIndisponivelException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public SegundoFatorIndisponivelException() {
        super("A verificação em duas etapas não está configurada neste sistema. Fale com o suporte.");
    }
}
