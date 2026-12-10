package br.com.gestaofutebol.calendario.dominio;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Compara a tabela calculada das partidas gravadas (T011) com a classificação oficial trazida por uma
 * fonte (T015). Diverge o time cuja posição ou pontuação não bate, inclusive o que só aparece numa das
 * tabelas. O número de jogos vai junto, porque costuma explicar a diferença (partida que ainda não
 * entrou ou ficou pendente de revisão).
 */
public final class ConferenciaDaTabela {

    private ConferenciaDaTabela() {}

    /** Uma linha de qualquer das duas tabelas. */
    public record Linha(UUID timeId, int posicao, int pontos, int jogos) {
        public Linha {
            Objects.requireNonNull(timeId, "timeId");
        }
    }

    /** O que difere para um time. Lado ausente fica nulo. */
    public record Diferenca(
            UUID timeId,
            String time,
            Integer posicaoCalculada,
            Integer pontosCalculados,
            Integer jogosCalculados,
            Integer posicaoOficial,
            Integer pontosOficiais,
            Integer jogosOficiais) {

        /** "Grêmio: 4º com 55 pts (34 j) na calculada, 3º com 58 pts (35 j) na oficial". */
        public String descrever() {
            return time + ": " + lado(posicaoCalculada, pontosCalculados, jogosCalculados) + " na calculada, "
                    + lado(posicaoOficial, pontosOficiais, jogosOficiais) + " na oficial";
        }

        private static String lado(Integer posicao, Integer pontos, Integer jogos) {
            if (posicao == null) {
                return "fora da tabela";
            }
            return posicao + "º com " + pontos + " pts (" + jogos + " j)";
        }
    }

    /**
     * Diferenças na ordem da tabela oficial; os times que só a calculada tem vêm no fim, na ordem dela.
     * Lista vazia: as tabelas batem.
     *
     * @param nomes nome de cada time, para a descrição
     */
    public static List<Diferenca> comparar(List<Linha> calculada, List<Linha> oficial, Function<UUID, String> nomes) {
        Map<UUID, Linha> calculadas = porTime(calculada);
        Map<UUID, Linha> oficiais = porTime(oficial);
        List<Diferenca> diferencas = new ArrayList<>();
        oficial.stream().sorted(Comparator.comparingInt(Linha::posicao)).forEach(o -> {
            Linha c = calculadas.get(o.timeId());
            if (c == null || c.posicao() != o.posicao() || c.pontos() != o.pontos()) {
                diferencas.add(diferenca(o.timeId(), nomes, c, o));
            }
        });
        calculada.stream()
                .sorted(Comparator.comparingInt(Linha::posicao))
                .filter(c -> !oficiais.containsKey(c.timeId()))
                .forEach(c -> diferencas.add(diferenca(c.timeId(), nomes, c, null)));
        return List.copyOf(diferencas);
    }

    /** Identifica o conjunto de diferenças: a mesma divergência tem a mesma chave. */
    public static String chave(List<Diferenca> diferencas) {
        String conteudo = diferencas.stream()
                .map(d -> d.timeId() + ":" + d.posicaoCalculada() + ":" + d.pontosCalculados() + ":"
                        + d.posicaoOficial() + ":" + d.pontosOficiais())
                .sorted()
                .collect(Collectors.joining("|"));
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(conteudo.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Diferenca diferenca(UUID timeId, Function<UUID, String> nomes, Linha c, Linha o) {
        return new Diferenca(
                timeId,
                Objects.requireNonNullElse(nomes.apply(timeId), "Time"),
                c == null ? null : c.posicao(),
                c == null ? null : c.pontos(),
                c == null ? null : c.jogos(),
                o == null ? null : o.posicao(),
                o == null ? null : o.pontos(),
                o == null ? null : o.jogos());
    }

    private static Map<UUID, Linha> porTime(List<Linha> linhas) {
        Map<UUID, Linha> mapa = new LinkedHashMap<>();
        for (Linha l : linhas) {
            if (mapa.putIfAbsent(l.timeId(), l) != null) {
                throw new IllegalArgumentException("time repetido na tabela: " + l.timeId());
            }
        }
        return mapa;
    }
}
