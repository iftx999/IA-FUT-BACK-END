package br.com.gestaofutebol.compartilhado.dominio;

import java.util.List;
import java.util.function.Function;

/** Página de resultados, independente de framework. {@code pagina} começa em 0. */
public record Pagina<T>(List<T> itens, int pagina, int tamanho, long total) {

    public Pagina {
        itens = List.copyOf(itens);
    }

    /** Recorta em memória uma lista já completa e ordenada (listas pequenas, como as do clube). */
    public static <T> Pagina<T> de(List<T> todos, PedidoPagina pedido) {
        int inicio = Math.min(pedido.pagina() * pedido.tamanho(), todos.size());
        int fim = Math.min(inicio + pedido.tamanho(), todos.size());
        return new Pagina<>(todos.subList(inicio, fim), pedido.pagina(), pedido.tamanho(), todos.size());
    }

    public int totalPaginas() {
        return tamanho == 0 ? 0 : (int) Math.ceil((double) total / tamanho);
    }

    public <R> Pagina<R> map(Function<T, R> conversor) {
        return new Pagina<>(itens.stream().map(conversor).toList(), pagina, tamanho, total);
    }
}
