package br.com.gestaofutebol.calendario.dominio;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Fixture {@code classificacao/campeonato-curto.json}: campeonato curto completo com a tabela esperada. */
public record CampeonatoCurto(List<String> times, List<JogoDoArquivo> jogos, JsonNode esperado) {

    public record JogoDoArquivo(
            int rodada, Instant dataHora, String mandante, String visitante, int golsMandante, int golsVisitante) {}

    public static CampeonatoCurto ler() {
        try (InputStream in = CampeonatoCurto.class.getResourceAsStream("/classificacao/campeonato-curto.json")) {
            JsonNode raiz = JsonMapper.builder().build().readTree(in);
            List<String> times = new ArrayList<>();
            raiz.path("times").forEach(t -> times.add(t.asString()));
            Instant inicio = Instant.parse("2026-05-03T19:00:00Z");
            List<JogoDoArquivo> jogos = new ArrayList<>();
            int i = 0;
            for (JsonNode j : raiz.path("jogos")) {
                int rodada = j.path("rodada").asInt();
                jogos.add(new JogoDoArquivo(
                        rodada,
                        inicio.plus(7L * (rodada - 1), ChronoUnit.DAYS).plus(i++ % 2, ChronoUnit.HOURS),
                        j.path("mandante").asString(),
                        j.path("visitante").asString(),
                        j.path("placar").get(0).asInt(),
                        j.path("placar").get(1).asInt()));
            }
            return new CampeonatoCurto(List.copyOf(times), List.copyOf(jogos), raiz.path("esperado"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Pares [time, pontos] de uma visão esperada. */
    public List<String> ordem(String visao) {
        List<String> ordem = new ArrayList<>();
        esperado.path(visao)
                .forEach(n -> ordem.add(
                        n.isArray()
                                ? n.get(0).asString()
                                : n.isObject() ? n.path("time").asString() : n.asString()));
        return ordem;
    }

    public List<Integer> pontos(String visao) {
        List<Integer> pontos = new ArrayList<>();
        esperado.path(visao)
                .forEach(n -> pontos.add(
                        n.isArray() ? n.get(1).asInt() : n.path("pontos").asInt()));
        return pontos;
    }
}
