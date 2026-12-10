package br.com.gestaofutebol.carga.dominio;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;

/**
 * Indicadores de jogo de um atleta num período: jogos e minutos, jogos em sequência (partidas
 * seguidas do clube em que o atleta entrou em campo, contando da mais recente para trás), último jogo
 * e menor intervalo entre dois jogos seguidos dele. Só contam partidas com escalação registrada.
 */
public record ResumoDeJogos(
        int jogos,
        int minutos,
        int jogosEmSequencia,
        LocalDate ultimoJogo,
        Long diasDesdeUltimoJogo,
        Long menorIntervaloDias) {

    public static ResumoDeJogos de(List<JogoDisputado> jogosDoClube, LocalDate hoje) {
        List<JogoDisputado> ordenados = jogosDoClube.stream()
                .filter(j -> !j.data().isAfter(hoje))
                .sorted(Comparator.comparing(JogoDisputado::data).reversed())
                .toList();
        List<JogoDisputado> jogados =
                ordenados.stream().filter(JogoDisputado::jogou).toList();
        int sequencia = 0;
        for (JogoDisputado j : ordenados) {
            if (!j.jogou()) {
                break;
            }
            sequencia++;
        }
        LocalDate ultimo = jogados.isEmpty() ? null : jogados.getFirst().data();
        Long menor = null;
        for (int i = 1; i < jogados.size(); i++) {
            long dias = ChronoUnit.DAYS.between(
                    jogados.get(i).data(), jogados.get(i - 1).data());
            if (menor == null || dias < menor) {
                menor = dias;
            }
        }
        return new ResumoDeJogos(
                jogados.size(),
                jogados.stream().mapToInt(JogoDisputado::minutos).sum(),
                sequencia,
                ultimo,
                ultimo == null ? null : ChronoUnit.DAYS.between(ultimo, hoje),
                menor);
    }
}
