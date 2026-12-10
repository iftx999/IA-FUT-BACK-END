package br.com.gestaofutebol.calendario.dominio;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Chaves de uma competição de mata-mata: por fase (rodada), os confrontos entre dois times com seus
 * jogos (ida e volta, ou jogo único) e o placar agregado dos jogos encerrados.
 */
public final class Chaveamento {

    /** Confronto de uma fase. {@code timeA} é o mandante do primeiro jogo. */
    public record Confronto(UUID timeA, UUID timeB, List<Partida> partidas, int golsA, int golsB, boolean encerrado) {

        /**
         * Quem avançou pelo placar agregado. Vazio se ainda há jogo ou se o agregado empatou (pênaltis
         * e gol fora não são registrados na fase 1).
         */
        public Optional<UUID> vencedor() {
            if (!encerrado || golsA == golsB) {
                return Optional.empty();
            }
            return Optional.of(golsA > golsB ? timeA : timeB);
        }
    }

    public record Fase(Rodada rodada, List<Confronto> confrontos) {}

    private Chaveamento() {}

    public static List<Fase> montar(List<Rodada> rodadas, List<Partida> partidas) {
        List<Fase> fases = new ArrayList<>();
        for (Rodada rodada :
                rodadas.stream().sorted(Comparator.comparingInt(Rodada::numero)).toList()) {
            Map<Set<UUID>, List<Partida>> porPar = new LinkedHashMap<>();
            partidas.stream()
                    .filter(p -> p.rodadaId().equals(rodada.id()))
                    .sorted(Comparator.comparing(Partida::dataHora).thenComparing(Partida::id))
                    .forEach(
                            p -> porPar.computeIfAbsent(Set.of(p.mandanteId(), p.visitanteId()), k -> new ArrayList<>())
                                    .add(p));
            List<Confronto> confrontos =
                    porPar.values().stream().map(Chaveamento::confronto).toList();
            if (!confrontos.isEmpty()) {
                fases.add(new Fase(rodada, confrontos));
            }
        }
        return fases;
    }

    private static Confronto confronto(List<Partida> jogos) {
        UUID a = jogos.getFirst().mandanteId();
        UUID b = jogos.getFirst().visitanteId();
        int golsA = 0;
        int golsB = 0;
        boolean encerrado = true;
        for (Partida p : jogos) {
            if (p.situacao() != SituacaoPartida.ENCERRADA) {
                encerrado = false;
                continue;
            }
            boolean aEmCasa = p.mandanteId().equals(a);
            golsA += aEmCasa ? p.placar().golsMandante() : p.placar().golsVisitante();
            golsB += aEmCasa ? p.placar().golsVisitante() : p.placar().golsMandante();
        }
        return new Confronto(a, b, List.copyOf(jogos), golsA, golsB, encerrado);
    }
}
