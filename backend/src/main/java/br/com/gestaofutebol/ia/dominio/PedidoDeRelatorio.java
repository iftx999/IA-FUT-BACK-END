package br.com.gestaofutebol.ia.dominio;

import java.util.List;

/**
 * Dossiê do adversário para o LLM redigir (T025), por seções. Cada item é uma métrica calculada por
 * código ou um fato verificado, com id para citação e selo de confiança. Seção sem dado não vai: quem
 * monta o pedido escreve "sem dado" nela.
 *
 * @param partida descrição da partida, ou nulo
 */
public record PedidoDeRelatorio(String adversario, String partida, List<SecaoDoPedido> secoes) {

    public PedidoDeRelatorio {
        secoes = List.copyOf(secoes);
    }

    /** @param codigo CARTOES, LESOES, ESCALACAO, COMO_JOGA, BOLA_PARADA ou CRUZAMENTO */
    public record SecaoDoPedido(String codigo, String titulo, List<ItemDoDossie> itens) {

        public SecaoDoPedido {
            itens = List.copyOf(itens);
        }
    }

    /**
     * @param selo CONFIRMADO_OFICIAL, IMPRENSA ou NAO_CONFIRMADO
     * @param tipo RISCO, ATENCAO ou VANTAGEM nos itens do cruzamento; nulo nos demais
     */
    public record ItemDoDossie(String id, String descricao, String selo, String tipo) {}
}
