package br.com.gestaofutebol.ia.dominio;

/** Serviço de IA fora do ar, lento demais ou com o provedor do LLM indisponível. Vale tentar depois. */
public class IaIndisponivelException extends RuntimeException {

    public IaIndisponivelException(String mensagem) {
        super(mensagem);
    }

    public IaIndisponivelException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
