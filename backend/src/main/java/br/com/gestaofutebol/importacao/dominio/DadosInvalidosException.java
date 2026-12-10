package br.com.gestaofutebol.importacao.dominio;

/** O conteúdo da coleta não pôde ser lido. Nada dele é importado; repetir não adianta. */
public class DadosInvalidosException extends RuntimeException {

    public DadosInvalidosException(String mensagem) {
        super(mensagem);
    }

    public DadosInvalidosException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
