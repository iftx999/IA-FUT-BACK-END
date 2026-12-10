package br.com.gestaofutebol.identidade.dominio;

/** Porta para hash e verificação de senha. */
public interface CodificadorDeSenha {

    String codificar(String senhaEmClaro);

    boolean confere(String senhaEmClaro, String hash);

    /**
     * Executa uma verificação de custo equivalente sem usuário real, para que o tempo de resposta não
     * revele se o e-mail existe.
     */
    void simularVerificacao(String senhaEmClaro);
}
