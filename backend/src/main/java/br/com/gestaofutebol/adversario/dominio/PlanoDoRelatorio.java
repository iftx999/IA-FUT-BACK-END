package br.com.gestaofutebol.adversario.dominio;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * O que o relatório pode dizer, seção por seção, antes do LLM: os itens que sustentam as afirmações e as
 * linhas de "sem dado" que o próprio sistema escreve. Sai da {@link MontagemDoRelatorio}.
 */
public record PlanoDoRelatorio(DossieGerado dossie, List<SecaoPlanejada> secoes) {

    public PlanoDoRelatorio {
        Objects.requireNonNull(dossie, "dossie");
        secoes = List.copyOf(secoes);
    }

    /**
     * @param itens o que o LLM recebe para redigir esta seção; vazio, a seção não vai ao LLM
     * @param semDado frases fixas sobre o que falta, escritas pelo sistema (nunca pelo LLM)
     */
    public record SecaoPlanejada(SecaoDoRelatorio secao, List<ItemDoRelatorio> itens, List<String> semDado) {

        public SecaoPlanejada {
            Objects.requireNonNull(secao, "secao");
            itens = List.copyOf(itens);
            semDado = List.copyOf(semDado);
        }
    }

    /** Seções que vão ao LLM (as que têm itens). */
    public List<SecaoPlanejada> paraRedigir() {
        return secoes.stream().filter(s -> !s.itens().isEmpty()).toList();
    }

    public List<ItemDoRelatorio> itens() {
        return secoes.stream().flatMap(s -> s.itens().stream()).toList();
    }

    public Optional<ItemDoRelatorio> item(String id) {
        return itens().stream().filter(i -> i.id().equals(id)).findFirst();
    }
}
