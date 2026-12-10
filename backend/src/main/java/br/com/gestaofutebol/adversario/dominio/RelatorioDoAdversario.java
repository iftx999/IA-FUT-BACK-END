package br.com.gestaofutebol.adversario.dominio;

import br.com.gestaofutebol.verificacao.dominio.SeloDoRelatorio;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Relatório do adversário validado (T025): o conteúdo que a comissão lê. Toda afirmação cita itens do
 * dossiê e tem selo; o que falta aparece em "sem dado".
 *
 * @param formato versão da estrutura; muda quando um campo mudar de sentido
 * @param itens tudo o que o relatório podia afirmar, com as origens (rastreio até partidas e fatos)
 * @param modelo modelo que redigiu; nulo quando nenhuma seção tinha dado e o LLM não foi chamado
 * @param paragrafosRemovidos parágrafos sem citação (ou, no cruzamento, sem item dele) descartados na validação
 */
public record RelatorioDoAdversario(
        int formato,
        UUID partidaId,
        UUID dossieId,
        int dossieVersao,
        UUID adversarioId,
        String adversarioNome,
        List<SecaoEscrita> secoes,
        List<ItemDoRelatorio> itens,
        String modelo,
        String versaoPrompt,
        int tentativas,
        int paragrafosRemovidos) {

    public static final int FORMATO_ATUAL = 1;

    public RelatorioDoAdversario {
        Objects.requireNonNull(partidaId, "partidaId");
        secoes = List.copyOf(secoes);
        itens = List.copyOf(itens);
    }

    /** Seção como a comissão lê: afirmações redigidas e o que falta. */
    public record SecaoEscrita(
            SecaoDoRelatorio secao, String titulo, List<Afirmacao> afirmacoes, List<String> semDado) {

        public SecaoEscrita {
            afirmacoes = List.copyOf(afirmacoes);
            semDado = List.copyOf(semDado);
        }
    }

    /**
     * Um parágrafo do relatório.
     *
     * @param selo o mais fraco entre os itens citados
     * @param itens ids dos itens citados
     */
    public record Afirmacao(String texto, SeloDoRelatorio selo, List<String> itens) {

        public Afirmacao {
            Objects.requireNonNull(texto, "texto");
            Objects.requireNonNull(selo, "selo");
            itens = List.copyOf(itens);
        }
    }

    /** Fatos verificados por trás das afirmações (pelas origens dos itens citados), sem repetição. */
    public Set<UUID> fatosCitados() {
        Map<String, ItemDoRelatorio> porId =
                itens.stream().collect(Collectors.toMap(ItemDoRelatorio::id, Function.identity()));
        Set<UUID> fatos = new LinkedHashSet<>();
        secoes.stream()
                .flatMap(s -> s.afirmacoes().stream())
                .flatMap(a -> a.itens().stream())
                .map(porId::get)
                .filter(Objects::nonNull)
                .flatMap(i -> i.origens().stream())
                .filter(o -> o.tipo() == Origem.Tipo.FATO)
                .forEach(o -> fatos.add(o.id()));
        return fatos;
    }
}
