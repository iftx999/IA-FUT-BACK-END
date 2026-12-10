package br.com.gestaofutebol.compartilhado.adaptadores.web;

import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import java.util.List;
import java.util.function.Function;

/** Formato padrão de lista paginada na API. {@code pagina} começa em 0. */
public record PaginaResposta<T>(List<T> itens, int pagina, int tamanho, long totalItens, int totalPaginas) {

    public static <D, T> PaginaResposta<T> de(Pagina<D> pagina, Function<D, T> conversor) {
        Pagina<T> convertida = pagina.map(conversor);
        return new PaginaResposta<>(
                convertida.itens(),
                convertida.pagina(),
                convertida.tamanho(),
                convertida.total(),
                convertida.totalPaginas());
    }
}
