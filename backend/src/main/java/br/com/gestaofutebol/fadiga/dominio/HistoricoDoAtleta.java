package br.com.gestaofutebol.fadiga.dominio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * O que o motor sabe de um atleta até a data avaliada.
 *
 * @param jogos partidas encerradas do clube com escalação (minutos 0 = não jogou)
 * @param treinos sessões de treino lançadas para o atleta
 * @param partidasSemEscalacao datas de partidas encerradas do clube sem escalação: nelas os minutos são
 *     desconhecidos
 * @param diasComCargaNoClube dias em que o clube lançou carga para algum atleta
 */
public record HistoricoDoAtleta(
        LocalDate referencia,
        List<Jogo> jogos,
        List<Treino> treinos,
        List<LocalDate> partidasSemEscalacao,
        Set<LocalDate> diasComCargaNoClube) {

    public record Jogo(LocalDate data, int minutos) {}

    public record Treino(LocalDate data, BigDecimal carga) {}

    public HistoricoDoAtleta {
        jogos = List.copyOf(jogos);
        treinos = List.copyOf(treinos);
        partidasSemEscalacao = List.copyOf(partidasSemEscalacao);
        diasComCargaNoClube = Set.copyOf(diasComCargaNoClube);
    }
}
