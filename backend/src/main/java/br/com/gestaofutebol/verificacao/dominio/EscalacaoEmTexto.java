package br.com.gestaofutebol.verificacao.dominio;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Escalação usada num jogo como o fato {@link TipoDeFato#ESCALACAO} a guarda (T029). O valor do fato só tem
 * campos de texto: aqui fica, num lugar só, como a escalação vira texto e volta.
 *
 * @param formacao nulo quando a fonte não publicou
 * @param titulares na ordem da fonte (goleiro primeiro)
 */
public record EscalacaoEmTexto(String formacao, List<Titular> titulares, List<String> reservas) {

    private static final String SEPARADOR = "; ";
    private static final String VAZIO = "-";

    /** {@code posicao}: GOLEIRO, DEFESA, MEIO ou ATAQUE; nula sem informação. */
    public record Titular(String nome, String posicao, Integer linha, Integer coluna) {

        public Titular {
            Objects.requireNonNull(nome, "nome");
        }
    }

    public EscalacaoEmTexto {
        titulares = List.copyOf(titulares);
        reservas = reservas == null ? List.of() : List.copyOf(reservas);
    }

    /** Campos do fato. {@code formacao} só entra quando existe. */
    public Map<String, String> paraValor() {
        var valor = new LinkedHashMap<String, String>();
        if (formacao != null) {
            valor.put("formacao", formacao);
        }
        valor.put("titulares", juntar(titulares.stream().map(Titular::nome).toList()));
        valor.put(
                "posicoes",
                titulares.stream()
                        .map(t -> t.posicao() == null ? VAZIO : t.posicao())
                        .collect(Collectors.joining(SEPARADOR)));
        valor.put(
                "grade",
                titulares.stream()
                        .map(t -> t.linha() == null || t.coluna() == null ? VAZIO : t.linha() + ":" + t.coluna())
                        .collect(Collectors.joining(SEPARADOR)));
        valor.put("reservas", juntar(reservas));
        return valor;
    }

    /** Vazio se o valor não tem uma escalação legível. */
    public static Optional<EscalacaoEmTexto> de(Map<String, String> valor) {
        List<String> nomes = separar(valor.get("titulares"));
        List<String> posicoes = separar(valor.get("posicoes"));
        List<String> grade = separar(valor.get("grade"));
        if (nomes.isEmpty() || posicoes.size() != nomes.size() || grade.size() != nomes.size()) {
            return Optional.empty();
        }
        List<Titular> titulares = new ArrayList<>();
        for (int i = 0; i < nomes.size(); i++) {
            String[] lugar = grade.get(i).split(":");
            boolean naGrade = lugar.length == 2 && lugar[0].matches("\\d{1,2}") && lugar[1].matches("\\d{1,2}");
            titulares.add(new Titular(
                    nomes.get(i),
                    VAZIO.equals(posicoes.get(i)) ? null : posicoes.get(i),
                    naGrade ? Integer.valueOf(lugar[0]) : null,
                    naGrade ? Integer.valueOf(lugar[1]) : null));
        }
        return Optional.of(new EscalacaoEmTexto(valor.get("formacao"), titulares, separar(valor.get("reservas"))));
    }

    private static String juntar(List<String> nomes) {
        return nomes.stream().map(n -> n.replace(';', ' ').strip()).collect(Collectors.joining(SEPARADOR));
    }

    private static List<String> separar(String texto) {
        return texto == null || texto.isBlank()
                ? List.of()
                : Arrays.stream(texto.split(";"))
                        .map(String::strip)
                        .filter(s -> !s.isEmpty())
                        .toList();
    }
}
