package br.com.gestaofutebol.ingestao.dominio;

/**
 * Porta de cada fonte externa (API, RSS, página autorizada). A implementação só busca e devolve o dado
 * bruto; timeout, novas tentativas, limite de requisições e gravação ficam com a ingestão.
 *
 * <p>Lance {@link ColetaRecusadaException} para falhas que não adianta repetir.
 */
public interface ConectorDeFonte {

    /** Identificador gravado em {@link FonteDados#conector()}. */
    String codigo();

    DadoBruto buscar(ContextoDeColeta contexto);

    /** Nome do conector para o usuário, no catálogo de fontes (T020). */
    default String descricao() {
        return codigo();
    }

    /** A fonte precisa de URL para este conector. */
    default boolean exigeUrl() {
        return true;
    }

    /** Exemplo de URL aceita, para a tela; nulo se não há. */
    default String exemploDeUrl() {
        return null;
    }

    /**
     * Confere, ao cadastrar ou trocar a URL, se o conector sabe coletar dela (T020). Pode consultar a
     * fonte (ex.: ler o feed RSS uma vez). O padrão aceita qualquer URL.
     *
     * @throws IllegalArgumentException com o motivo, se a URL não serve
     */
    default void verificarUrl(String url) {}
}
