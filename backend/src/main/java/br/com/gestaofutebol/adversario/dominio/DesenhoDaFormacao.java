package br.com.gestaofutebol.adversario.dominio;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Onde cada um dos 11 fica no campo numa formação como "4-2-3-1" (T029). Os lugares saem do goleiro ao
 * ataque e, em cada linha, da direita para a esquerda: é a ordem em que a imprensa e as APIs listam os
 * titulares. Vale para qualquer formação com dez jogadores de linha, inclusive as que o campo do clube
 * não oferece.
 */
public final class DesenhoDaFormacao {

    public static final int TITULARES = 11;

    private static final double GOLEIRO_Y = 6;
    private static final double DEFESA_Y = 23;
    private static final double ATAQUE_Y = 82;

    /** {@code x} da esquerda (0) à direita (100), {@code y} do próprio gol (0) ao do rival (100). */
    public record Lugar(LinhaDoCampo linha, double x, double y) {}

    private DesenhoDaFormacao() {}

    /** Jogadores por linha, sem o goleiro; vazio se não for uma formação de dez jogadores de linha. */
    static List<Integer> linhas(String formacao) {
        if (formacao == null || !formacao.matches("[1-9](-[1-9]){1,5}")) {
            return List.of();
        }
        List<Integer> linhas = new ArrayList<>();
        for (String n : formacao.split("-")) {
            linhas.add(Integer.valueOf(n));
        }
        return linhas.stream().mapToInt(Integer::intValue).sum() == TITULARES - 1 ? linhas : List.of();
    }

    public static boolean desenha(String formacao) {
        return !linhas(formacao).isEmpty();
    }

    /** Os 11 lugares; vazio se a formação não puder ser desenhada. */
    public static List<Lugar> lugares(String formacao) {
        List<Integer> linhas = linhas(formacao);
        if (linhas.isEmpty()) {
            return List.of();
        }
        List<Lugar> lugares = new ArrayList<>();
        lugares.add(new Lugar(LinhaDoCampo.GOLEIRO, 50, GOLEIRO_Y));
        for (int i = 0; i < linhas.size(); i++) {
            double y = linhas.size() == 1
                    ? DEFESA_Y
                    : arredondar(DEFESA_Y + (ATAQUE_Y - DEFESA_Y) * i / (linhas.size() - 1));
            LinhaDoCampo linha =
                    i == 0 ? LinhaDoCampo.DEFESA : i == linhas.size() - 1 ? LinhaDoCampo.ATAQUE : LinhaDoCampo.MEIO;
            int n = linhas.get(i);
            // Linhas com mais gente ocupam mais a largura do campo.
            double largura = n == 1 ? 0 : Math.min(74, 12 + 16.0 * n);
            for (int j = 0; j < n; j++) {
                double x = n == 1 ? 50 : 50 + largura / 2 - largura * j / (n - 1);
                lugares.add(new Lugar(linha, arredondar(x), y));
            }
        }
        return List.copyOf(lugares);
    }

    /**
     * Os grupos de nomes do texto (goleiro; defesa; ...) cabem nas linhas da formação? "1, 4, 5, 1" cabe no
     * 4-2-3-1 (o meio veio junto), mas não no 4-3-3.
     */
    static boolean cabe(String formacao, List<Integer> grupos) {
        List<Integer> linhas = linhas(formacao);
        if (linhas.isEmpty()) {
            return false;
        }
        Set<Integer> limites = new HashSet<>();
        int soma = 1;
        limites.add(soma);
        for (int n : linhas) {
            soma += n;
            limites.add(soma);
        }
        int lidos = 0;
        for (int g : grupos) {
            lidos += g;
            if (!limites.contains(lidos)) {
                return false;
            }
        }
        return lidos == TITULARES;
    }

    private static double arredondar(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
