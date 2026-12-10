package br.com.gestaofutebol.compartilhado.dominio;

/** Pedido de página. {@code pagina} começa em 0. */
public record PedidoPagina(int pagina, int tamanho) {

    public static final int TAMANHO_MAXIMO = 100;

    public PedidoPagina {
        if (pagina < 0) {
            throw new IllegalArgumentException("pagina não pode ser negativa");
        }
        if (tamanho < 1 || tamanho > TAMANHO_MAXIMO) {
            throw new IllegalArgumentException("tamanho deve estar entre 1 e " + TAMANHO_MAXIMO);
        }
    }
}
