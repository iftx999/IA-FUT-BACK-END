package br.com.gestaofutebol.adversario.dominio;

import br.com.gestaofutebol.verificacao.dominio.SeloDoRelatorio;
import java.util.List;
import java.util.Objects;

/**
 * Seu elenco diante do adversário (T030): riscos, pontos de atenção e vantagens calculados por código. É
 * tudo o que o LLM pode usar para sugerir; o que falta vira "sem dado", escrito pelo sistema.
 */
public record Cruzamento(List<Item> itens, List<String> semDado) {

    public Cruzamento {
        itens = List.copyOf(itens);
        semDado = List.copyOf(semDado);
    }

    /** @param origens partidas, fatos e atletas do clube que sustentam o item */
    public record Item(TipoDeItem tipo, String descricao, SeloDoRelatorio selo, List<Origem> origens) {

        public Item {
            Objects.requireNonNull(tipo, "tipo");
            Objects.requireNonNull(descricao, "descricao");
            Objects.requireNonNull(selo, "selo");
            origens = List.copyOf(origens);
        }
    }
}
