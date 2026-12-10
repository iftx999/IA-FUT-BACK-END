package br.com.gestaofutebol.adversario.dominio;

import br.com.gestaofutebol.verificacao.dominio.SeloDoRelatorio;
import java.util.List;
import java.util.Objects;

/**
 * O que o LLM pode afirmar: uma métrica do dossiê ou um fato verificado, numa frase com os números já
 * calculados, com selo e origens.
 *
 * @param id curto e único no relatório ("C1", "J2"); é o que o texto cita
 * @param tipo risco, atenção ou vantagem; só no cruzamento (T030), e nulo nos relatórios anteriores a ela
 * @param origens partidas, fatos e atletas do clube de onde o item saiu
 */
public record ItemDoRelatorio(
        String id,
        SecaoDoRelatorio secao,
        TipoDeItem tipo,
        String descricao,
        SeloDoRelatorio selo,
        List<Origem> origens) {

    public ItemDoRelatorio {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(secao, "secao");
        Objects.requireNonNull(descricao, "descricao");
        Objects.requireNonNull(selo, "selo");
        origens = List.copyOf(origens);
    }
}
