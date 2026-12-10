package br.com.gestaofutebol.importacao.dominio;

import br.com.gestaofutebol.compartilhado.dominio.TextoDeBusca;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * Normalização para comparar nomes da fonte com os do sistema: sem acento, minúsculas, sem pontuação.
 * Para times, também sem as siglas de associação ("EC", "FC", "SAF"...) e preposições, que as fontes
 * usam de jeitos diferentes ("Grêmio FBPA" e "Grêmio").
 */
public final class NomeNaFonte {

    private static final Set<String> PALAVRAS_DE_CLUBE = Set.of(
            "fc",
            "ec",
            "sc",
            "se",
            "ac",
            "cr",
            "afc",
            "fbpa",
            "cf",
            "saf",
            "ltda",
            "esporte",
            "esportes",
            "futebol",
            "clube",
            "club",
            "regatas",
            "associacao",
            "sociedade",
            "esportiva",
            "de",
            "do",
            "da",
            "dos",
            "das");

    private NomeNaFonte() {}

    public static String normalizar(String nome, TipoDeEntidade tipo) {
        String base = TextoDeBusca.normalizar(nome)
                .replaceAll("[^\\p{L}\\p{N} ]", " ")
                .replaceAll("\\s+", " ")
                .strip();
        if (tipo != TipoDeEntidade.TIME) {
            return base;
        }
        String semPalavras = String.join(
                " ",
                palavras(base).stream()
                        .filter(p -> !PALAVRAS_DE_CLUBE.contains(p))
                        .toList());
        return semPalavras.isEmpty() ? base : semPalavras;
    }

    static List<String> palavras(String normalizado) {
        return normalizado.isEmpty() ? List.of() : Arrays.asList(normalizado.split(" "));
    }
}
