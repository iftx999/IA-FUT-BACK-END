package br.com.gestaofutebol.ia.dominio;

/**
 * O serviço rejeitou a resposta do LLM (fora do formato ou contra as regras, mesmo depois das novas
 * tentativas) ou o modelo recusou o pedido. Nada da resposta deve ser usado.
 */
public class RespostaDaIaRejeitadaException extends RuntimeException {

    public RespostaDaIaRejeitadaException(String mensagem) {
        super(mensagem);
    }
}
