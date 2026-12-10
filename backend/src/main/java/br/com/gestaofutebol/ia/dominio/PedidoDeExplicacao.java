package br.com.gestaofutebol.ia.dominio;

import java.util.List;

/** Cenário da tabela já calculado, em itens, para o LLM explicar em linguagem simples (T033). */
public record PedidoDeExplicacao(String time, String competicao, List<Item> itens) {

    public PedidoDeExplicacao {
        itens = List.copyOf(itens);
    }

    public record Item(String id, String descricao) {}
}
