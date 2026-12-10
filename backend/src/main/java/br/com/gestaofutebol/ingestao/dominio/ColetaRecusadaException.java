package br.com.gestaofutebol.ingestao.dominio;

/**
 * Falha que não adianta repetir (credencial inválida, recurso inexistente, termos de uso). O conector
 * lança esta exceção para pular as novas tentativas.
 */
public class ColetaRecusadaException extends RuntimeException {

    public ColetaRecusadaException(String mensagem) {
        super(mensagem);
    }
}
