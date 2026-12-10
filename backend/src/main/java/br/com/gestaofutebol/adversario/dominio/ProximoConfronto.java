package br.com.gestaofutebol.adversario.dominio;

import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.SituacaoPartida;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Qual confronto o relatório automático prepara depois de uma partida encerrada (T026): o próximo jogo
 * agendado do clube, em qualquer competição. Puro.
 *
 * <p>Uma importação de temporada encerra muitas partidas de uma vez; só a última encerrada leva ao
 * próximo jogo. As anteriores são descartadas porque o clube já jogou depois delas.
 */
public final class ProximoConfronto {

    public static final String JOGO_POSTERIOR_ENCERRADO = "o clube já tem um jogo posterior encerrado";
    public static final String PROXIMO_JA_COMECOU = "o próximo jogo do clube já começou";

    private ProximoConfronto() {}

    /** O que fazer com o ciclo aberto pela partida encerrada. */
    public sealed interface Decisao {}

    /** Ainda não há próximo jogo cadastrado: esperar e reavaliar. */
    public record Aguardar() implements Decisao {}

    public record Descartar(String motivo) implements Decisao {}

    public record Preparar(Partida proxima) implements Decisao {}

    /**
     * @param encerrada a partida que abriu o ciclo
     * @param doTime partidas do time do clube, em qualquer ordem e competição
     */
    public static Decisao decidir(Partida encerrada, List<Partida> doTime, Instant agora) {
        Objects.requireNonNull(encerrada);
        List<Partida> depois = doTime.stream()
                .filter(p -> !p.id().equals(encerrada.id()))
                .filter(p -> p.dataHora().isAfter(encerrada.dataHora()))
                .sorted(Comparator.comparing(Partida::dataHora).thenComparing(Partida::id))
                .toList();
        if (depois.stream().anyMatch(p -> p.situacao() == SituacaoPartida.ENCERRADA)) {
            return new Descartar(JOGO_POSTERIOR_ENCERRADO);
        }
        if (depois.stream().anyMatch(p -> p.situacao() == SituacaoPartida.EM_ANDAMENTO)) {
            return new Descartar(PROXIMO_JA_COMECOU);
        }
        Optional<Partida> proxima = depois.stream()
                .filter(p -> p.situacao() == SituacaoPartida.AGENDADA)
                .filter(p -> p.dataHora().isAfter(agora))
                .findFirst();
        return proxima.<Decisao>map(Preparar::new).orElseGet(Aguardar::new);
    }
}
