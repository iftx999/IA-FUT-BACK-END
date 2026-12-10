package br.com.gestaofutebol.importacao.dominio;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Decide se um nome da fonte pode ser ligado sozinho a uma entidade do sistema. A regra é
 * conservadora: liga só quando há <b>exatamente um</b> candidato com o mesmo nome normalizado. Nome
 * parecido, abreviado ou homônimo vai para a revisão do analista, com sugestões; nunca por palpite.
 */
public final class Reconciliador {

    public record Candidato(UUID id, String nome) {
        public Candidato {
            Objects.requireNonNull(id);
            Objects.requireNonNull(nome);
        }
    }

    /** @param sugestoes candidatos parecidos, do mais parecido; vazio quando ligou ou nada se parece */
    public record Resultado(Optional<UUID> ligado, List<UUID> sugestoes) {
        public Resultado {
            sugestoes = List.copyOf(sugestoes);
        }
    }

    public static final int MAXIMO_DE_SUGESTOES = 5;

    private final double similaridadeMinima;

    /** @param similaridadeMinima de 0 a 1: abaixo disso o candidato não é nem sugerido */
    public Reconciliador(double similaridadeMinima) {
        if (similaridadeMinima <= 0 || similaridadeMinima > 1) {
            throw new IllegalArgumentException("similaridade mínima entre 0 (exclusive) e 1");
        }
        this.similaridadeMinima = similaridadeMinima;
    }

    public Resultado reconciliar(String nomeNaFonte, TipoDeEntidade tipo, List<Candidato> candidatos) {
        String alvo = NomeNaFonte.normalizar(nomeNaFonte, tipo);
        if (alvo.isEmpty()) {
            return new Resultado(Optional.empty(), List.of());
        }
        List<Candidato> iguais = candidatos.stream()
                .filter(c -> NomeNaFonte.normalizar(c.nome(), tipo).equals(alvo))
                .toList();
        if (iguais.size() == 1) {
            return new Resultado(Optional.of(iguais.getFirst().id()), List.of());
        }
        record Pontuado(UUID id, double nota) {}
        List<Pontuado> parecidos = new ArrayList<>();
        for (Candidato c : candidatos) {
            double nota = similaridade(alvo, NomeNaFonte.normalizar(c.nome(), tipo));
            if (nota >= similaridadeMinima) {
                parecidos.add(new Pontuado(c.id(), nota));
            }
        }
        List<UUID> sugestoes = parecidos.stream()
                .sorted(Comparator.comparingDouble(Pontuado::nota).reversed())
                .limit(MAXIMO_DE_SUGESTOES)
                .map(Pontuado::id)
                .toList();
        return new Resultado(Optional.empty(), sugestoes);
    }

    /**
     * Maior entre: semelhança de caracteres (Levenshtein), palavras em comum e abreviação ("G. Gómez"
     * e "Gustavo Gómez": mesma inicial e mesmo sobrenome).
     */
    static double similaridade(String a, String b) {
        if (a.isEmpty() || b.isEmpty()) {
            return 0;
        }
        if (a.equals(b)) {
            return 1;
        }
        double caracteres = 1.0 - (double) levenshtein(a, b) / Math.max(a.length(), b.length());
        List<String> pa = NomeNaFonte.palavras(a);
        List<String> pb = NomeNaFonte.palavras(b);
        Set<String> comuns = new HashSet<>(pa);
        comuns.retainAll(new HashSet<>(pb));
        Set<String> todas = new HashSet<>(pa);
        todas.addAll(pb);
        double palavras = (double) comuns.size() / todas.size();
        double contido = pa.size() != pb.size() && (pb.containsAll(pa) || pa.containsAll(pb)) ? 0.8 : 0;
        double abreviacao = abreviacao(pa, pb) || abreviacao(pb, pa) ? 0.85 : 0;
        return Math.max(Math.max(caracteres, palavras), Math.max(contido, abreviacao));
    }

    private static boolean abreviacao(List<String> curto, List<String> longo) {
        if (curto.size() < 2 || longo.size() < 2) {
            return false;
        }
        return curto.getLast().equals(longo.getLast())
                && curto.getFirst().length() == 1
                && longo.getFirst().startsWith(curto.getFirst());
    }

    private static int levenshtein(String a, String b) {
        int[] anterior = new int[b.length() + 1];
        int[] atual = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            anterior[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            atual[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int custo = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                atual[j] = Math.min(Math.min(atual[j - 1] + 1, anterior[j] + 1), anterior[j - 1] + custo);
            }
            int[] troca = anterior;
            anterior = atual;
            atual = troca;
        }
        return anterior[b.length()];
    }
}
