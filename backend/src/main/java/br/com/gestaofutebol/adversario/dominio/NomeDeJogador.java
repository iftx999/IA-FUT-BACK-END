package br.com.gestaofutebol.adversario.dominio;

import br.com.gestaofutebol.compartilhado.dominio.TextoDeBusca;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Compara nomes do mesmo time escritos por fontes diferentes (T029). Regra conservadora: nomes iguais sem
 * acento, ou um deles com o primeiro nome abreviado e o resto igual ("J. Alonso" e "Junior Alonso"). Só o
 * sobrenome, ou só o apelido, não basta: "Pedro" não é "João Pedro".
 */
public final class NomeDeJogador {

    private NomeDeJogador() {}

    public static boolean mesmo(String a, String b) {
        String na = TextoDeBusca.normalizar(a);
        String nb = TextoDeBusca.normalizar(b);
        if (na.isEmpty() || nb.isEmpty()) {
            return false;
        }
        return na.equals(nb) || abrevia(na, nb) || abrevia(nb, na);
    }

    /** O nome da lista que é o mesmo jogador; vazio se nenhum ou se mais de um servir. */
    public static Optional<String> achar(String nome, Collection<String> lista) {
        String normal = TextoDeBusca.normalizar(nome);
        List<String> iguais = lista.stream()
                .filter(n -> TextoDeBusca.normalizar(n).equals(normal))
                .distinct()
                .toList();
        if (!iguais.isEmpty()) {
            return Optional.of(iguais.getFirst());
        }
        List<String> servem =
                lista.stream().filter(n -> mesmo(nome, n)).distinct().toList();
        return servem.size() == 1 ? Optional.of(servem.getFirst()) : Optional.empty();
    }

    /** Têm alguma palavra em comum (3 letras ou mais): pode ser o mesmo jogador, sem certeza. */
    static boolean parecido(String a, String b) {
        Set<String> deA = new HashSet<>(Arrays.asList(TextoDeBusca.normalizar(a).split("\\s+")));
        return Arrays.stream(TextoDeBusca.normalizar(b).split("\\s+"))
                .anyMatch(p -> p.length() >= 3 && deA.contains(p));
    }

    /** "j. alonso" abrevia "junior alonso". */
    private static boolean abrevia(String curto, String longo) {
        int espacoCurto = curto.indexOf(' ');
        int espacoLongo = longo.indexOf(' ');
        if (espacoCurto < 0 || espacoLongo < 0) {
            return false;
        }
        String inicial = curto.substring(0, espacoCurto);
        return inicial.length() == 2
                && inicial.charAt(1) == '.'
                && inicial.charAt(0) == longo.charAt(0)
                && curto.substring(espacoCurto).equals(longo.substring(espacoLongo));
    }
}
