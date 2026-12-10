package br.com.gestaofutebol.importacao.dominio;

import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Posicao;
import br.com.gestaofutebol.importacao.dominio.CatalogoDaFonte.AtletaNaFonte;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Elenco da fonte como sugestão ao gestor (T036). Nada aqui cadastra: cada linha diz se o atleta já está
 * no elenco (ligado pelo id da fonte), se há no elenco um atleta de nome idêntico ainda sem ligação (para
 * ligar em vez de duplicar) e a única posição que dá para sugerir, a de goleiro.
 */
public final class SugestaoDeElenco {

    /**
     * @param noElenco atleta do clube ligado ao id da fonte; vazio se ainda não foi adicionado
     * @param homonimo atleta ativo do clube, sem ligação, com o mesmo nome (sem acento e caixa); só quando
     *     é um único e a linha ainda não está no elenco
     */
    public record Linha(
            AtletaNaFonte naFonte,
            LocalDate dataNascimento,
            Optional<Posicao> posicaoSugerida,
            Optional<Atleta> noElenco,
            Optional<Atleta> homonimo) {

        public Linha {
            Objects.requireNonNull(naFonte, "naFonte");
            Objects.requireNonNull(posicaoSugerida, "posicaoSugerida");
            Objects.requireNonNull(noElenco, "noElenco");
            Objects.requireNonNull(homonimo, "homonimo");
        }
    }

    private SugestaoDeElenco() {}

    /**
     * @param ligados id do atleta na fonte → atleta do clube (equivalências ligadas)
     * @param doClube atletas do clube, ativos e inativos
     */
    public static List<Linha> montar(
            List<AtletaNaFonte> elenco,
            Map<String, LocalDate> nascimentos,
            Map<String, UUID> ligados,
            List<Atleta> doClube) {
        Map<UUID, Atleta> porId = doClube.stream().collect(Collectors.toMap(Atleta::id, a -> a, (a, b) -> a));
        Set<UUID> jaLigados = new HashSet<>(ligados.values());
        Map<String, List<Atleta>> livresPorNome = doClube.stream()
                .filter(a -> a.ativo() && !jaLigados.contains(a.id()))
                .collect(Collectors.groupingBy(Atleta::nomeParaBusca));
        return elenco.stream()
                .map(a -> {
                    Optional<Atleta> noElenco =
                            Optional.ofNullable(ligados.get(a.id())).map(porId::get);
                    Optional<Atleta> homonimo = Optional.empty();
                    List<Atleta> mesmoNome =
                            livresPorNome.getOrDefault(Atleta.normalizarParaBusca(a.nome()), List.of());
                    if (noElenco.isEmpty() && mesmoNome.size() == 1) {
                        homonimo = Optional.of(mesmoNome.getFirst());
                    }
                    return new Linha(
                            a,
                            nascimentos.get(a.id()),
                            a.posicao() == null ? Optional.empty() : a.posicao().posicaoDefinida(),
                            noElenco,
                            homonimo);
                })
                .sorted(ORDEM)
                .toList();
    }

    /** Goleiros, defensores, meio-campistas, atacantes e sem posição; dentro do setor, pelo número. */
    private static final Comparator<Linha> ORDEM = Comparator.<Linha, Integer>comparing(
                    l -> l.naFonte().posicao() == null
                            ? PosicaoGeral.values().length
                            : l.naFonte().posicao().ordinal())
            .thenComparing(l -> l.naFonte().numero(), Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(l -> l.naFonte().nome());
}
