package br.com.gestaofutebol.adversario.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/** Somatório de partidas encerradas. Médias por jogo com duas casas, arredondadas para cima no meio. */
public record Desempenho(
        int jogos,
        int vitorias,
        int empates,
        int derrotas,
        int golsPro,
        int golsContra,
        BigDecimal mediaGolsPro,
        BigDecimal mediaGolsContra) {

    /** {@code jogos} não pode ser vazio: sem jogo, a métrica é "sem dado". */
    public static Desempenho de(List<JogoRecente> jogos) {
        if (jogos.isEmpty()) {
            throw new IllegalArgumentException("desempenho precisa de pelo menos um jogo");
        }
        int v = 0, e = 0, d = 0, pro = 0, contra = 0;
        for (JogoRecente j : jogos) {
            switch (j.resultado()) {
                case VITORIA -> v++;
                case EMPATE -> e++;
                case DERROTA -> d++;
            }
            pro += j.golsPro();
            contra += j.golsContra();
        }
        return new Desempenho(
                jogos.size(), v, e, d, pro, contra, media(pro, jogos.size()), media(contra, jogos.size()));
    }

    private static BigDecimal media(int gols, int jogos) {
        return BigDecimal.valueOf(gols).divide(BigDecimal.valueOf(jogos), 2, RoundingMode.HALF_UP);
    }
}
