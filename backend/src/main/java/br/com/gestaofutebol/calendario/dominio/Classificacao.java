package br.com.gestaofutebol.calendario.dominio;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Cálculo da tabela de pontos corridos a partir dos jogos encerrados. Regra pura: recebe jogos,
 * pontuação e a ordem dos critérios de desempate; não sabe de onde vêm.
 */
public final class Classificacao {

    /** Visão da tabela: todos os jogos, só os jogos em casa ou só os jogos fora. */
    public enum Mando {
        GERAL,
        MANDANTE,
        VISITANTE
    }

    public enum Resultado {
        VITORIA,
        EMPATE,
        DERROTA
    }

    /** Jogo encerrado com placar. */
    public record Jogo(
            UUID partidaId,
            int rodada,
            Instant dataHora,
            UUID mandanteId,
            UUID visitanteId,
            int golsMandante,
            int golsVisitante) {

        public Jogo {
            if (golsMandante < 0 || golsVisitante < 0) {
                throw new IllegalArgumentException("gols não podem ser negativos");
            }
        }

        Resultado resultadoDe(UUID time) {
            int pro = golsDe(time);
            int contra = golsContra(time);
            return pro > contra ? Resultado.VITORIA : pro == contra ? Resultado.EMPATE : Resultado.DERROTA;
        }

        int golsDe(UUID time) {
            return mandanteId.equals(time) ? golsMandante : golsVisitante;
        }

        int golsContra(UUID time) {
            return mandanteId.equals(time) ? golsVisitante : golsMandante;
        }
    }

    /** Pontos por vitória e por empate (derrota vale zero). Vêm da configuração. */
    public record Pontuacao(int vitoria, int empate) {
        public Pontuacao {
            if (vitoria < 1 || empate < 0 || empate >= vitoria) {
                throw new IllegalArgumentException("pontuação inválida");
            }
        }

        int de(Resultado r) {
            return switch (r) {
                case VITORIA -> vitoria;
                case EMPATE -> empate;
                case DERROTA -> 0;
            };
        }
    }

    /** Linha da tabela. {@code ultimos}: até cinco resultados, do mais recente para o mais antigo. */
    public record Linha(
            int posicao,
            UUID timeId,
            int pontos,
            int jogos,
            int vitorias,
            int empates,
            int derrotas,
            int golsPro,
            int golsContra,
            List<Resultado> ultimos) {

        public int saldo() {
            return golsPro - golsContra;
        }
    }

    public static final int ULTIMOS_JOGOS = 5;

    private final Pontuacao pontuacao;

    public Classificacao(Pontuacao pontuacao) {
        this.pontuacao = Objects.requireNonNull(pontuacao, "pontuacao");
    }

    /**
     * @param times todos os times da competição (quem ainda não jogou aparece zerado)
     * @param jogos jogos encerrados (de qualquer rodada; o filtro de rodada é aplicado aqui)
     * @param ateRodada considera só os jogos até essa rodada, se informada
     * @param nomes desempate final por nome, para a ordem ser sempre a mesma (sorteio não é feito)
     */
    public List<Linha> calcular(
            Collection<UUID> times,
            Collection<Jogo> jogos,
            Mando mando,
            Optional<Integer> ateRodada,
            List<CriterioDeDesempate> criterios,
            Map<UUID, String> nomes) {
        List<Jogo> considerados = jogos.stream()
                .filter(j -> ateRodada.map(r -> j.rodada() <= r).orElse(true))
                .toList();
        Map<UUID, Acumulado> porTime = new LinkedHashMap<>();
        times.forEach(t -> porTime.put(t, new Acumulado(t)));
        for (Jogo j : considerados) {
            if (mando != Mando.VISITANTE) {
                porTime.computeIfAbsent(j.mandanteId(), Acumulado::new).somar(j, j.mandanteId());
            }
            if (mando != Mando.MANDANTE) {
                porTime.computeIfAbsent(j.visitanteId(), Acumulado::new).somar(j, j.visitanteId());
            }
        }
        Comparator<Acumulado> porNome =
                Comparator.comparing(a -> nomes.getOrDefault(a.time, a.time.toString()), String.CASE_INSENSITIVE_ORDER);
        List<Acumulado> ordem =
                ordenar(new ArrayList<>(porTime.values()), criterios, new Base(considerados, mando), porNome);
        List<Linha> linhas = new ArrayList<>(ordem.size());
        for (int i = 0; i < ordem.size(); i++) {
            linhas.add(ordem.get(i).linha(i + 1));
        }
        return linhas;
    }

    /**
     * Jogos considerados e a visão. No confronto direto da visão "mandante" cada time soma só os
     * pontos dos jogos em que foi mandante (e vice-versa): a mesma base dos pontos da visão.
     */
    private record Base(List<Jogo> jogos, Mando mando) {}

    private List<Acumulado> ordenar(
            List<Acumulado> grupo, List<CriterioDeDesempate> criterios, Base base, Comparator<Acumulado> porNome) {
        grupo.sort(Comparator.comparingInt((Acumulado a) -> a.pontos).reversed());
        List<Acumulado> resultado = new ArrayList<>();
        for (List<Acumulado> empatados : empatesPor(grupo, a -> a.pontos)) {
            resultado.addAll(desempatar(empatados, criterios, base, porNome));
        }
        return resultado;
    }

    private List<Acumulado> desempatar(
            List<Acumulado> empatados, List<CriterioDeDesempate> criterios, Base base, Comparator<Acumulado> porNome) {
        if (empatados.size() < 2) {
            return empatados;
        }
        if (criterios.isEmpty()) {
            return empatados.stream().sorted(porNome).toList();
        }
        CriterioDeDesempate criterio = criterios.getFirst();
        List<CriterioDeDesempate> restantes = criterios.subList(1, criterios.size());
        Map<UUID, Integer> valor = valores(criterio, empatados, base);
        List<Acumulado> ordenados = new ArrayList<>(empatados);
        ordenados.sort(
                Comparator.comparingInt((Acumulado a) -> valor.get(a.time)).reversed());
        List<Acumulado> resultado = new ArrayList<>();
        for (List<Acumulado> sub : empatesPor(ordenados, a -> valor.get(a.time))) {
            resultado.addAll(desempatar(sub, restantes, base, porNome));
        }
        return resultado;
    }

    /** Valor do critério para cada time empatado; maior é melhor. */
    private Map<UUID, Integer> valores(CriterioDeDesempate criterio, List<Acumulado> empatados, Base base) {
        Map<UUID, Integer> valor = new HashMap<>();
        if (criterio == CriterioDeDesempate.CONFRONTO_DIRETO) {
            Set<UUID> grupo = empatados.stream().map(a -> a.time).collect(Collectors.toSet());
            empatados.forEach(a -> valor.put(a.time, 0));
            base.jogos().stream()
                    .filter(j -> grupo.contains(j.mandanteId()) && grupo.contains(j.visitanteId()))
                    .forEach(j -> {
                        if (base.mando() != Mando.VISITANTE) {
                            valor.merge(j.mandanteId(), pontuacao.de(j.resultadoDe(j.mandanteId())), Integer::sum);
                        }
                        if (base.mando() != Mando.MANDANTE) {
                            valor.merge(j.visitanteId(), pontuacao.de(j.resultadoDe(j.visitanteId())), Integer::sum);
                        }
                    });
            return valor;
        }
        for (Acumulado a : empatados) {
            valor.put(
                    a.time,
                    switch (criterio) {
                        case VITORIAS -> a.vitorias;
                        case SALDO_DE_GOLS -> a.golsPro - a.golsContra;
                        case GOLS_PRO -> a.golsPro;
                        case MENOS_GOLS_CONTRA -> -a.golsContra;
                        case VITORIAS_COMO_VISITANTE -> a.vitoriasFora;
                        case GOLS_PRO_COMO_VISITANTE -> a.golsProFora;
                        case CONFRONTO_DIRETO -> throw new IllegalStateException();
                    });
        }
        return valor;
    }

    /** Quebra uma lista já ordenada em blocos com o mesmo valor. */
    private static List<List<Acumulado>> empatesPor(List<Acumulado> ordenados, Function<Acumulado, Integer> chave) {
        List<List<Acumulado>> blocos = new ArrayList<>();
        for (Acumulado a : ordenados) {
            if (blocos.isEmpty() || !chave.apply(blocos.getLast().getFirst()).equals(chave.apply(a))) {
                blocos.add(new ArrayList<>());
            }
            blocos.getLast().add(a);
        }
        return blocos;
    }

    private final class Acumulado {
        final UUID time;
        int pontos;
        int vitorias;
        int empates;
        int derrotas;
        int golsPro;
        int golsContra;
        int vitoriasFora;
        int golsProFora;
        final List<Jogo> disputados = new ArrayList<>();

        Acumulado(UUID time) {
            this.time = time;
        }

        void somar(Jogo j, UUID t) {
            Resultado r = j.resultadoDe(t);
            pontos += pontuacao.de(r);
            switch (r) {
                case VITORIA -> vitorias++;
                case EMPATE -> empates++;
                case DERROTA -> derrotas++;
            }
            golsPro += j.golsDe(t);
            golsContra += j.golsContra(t);
            if (j.visitanteId().equals(t)) {
                golsProFora += j.golsDe(t);
                if (r == Resultado.VITORIA) {
                    vitoriasFora++;
                }
            }
            disputados.add(j);
        }

        Linha linha(int posicao) {
            List<Resultado> ultimos = disputados.stream()
                    .sorted(Comparator.comparing(Jogo::dataHora).reversed())
                    .limit(ULTIMOS_JOGOS)
                    .map(j -> j.resultadoDe(time))
                    .toList();
            return new Linha(
                    posicao,
                    time,
                    pontos,
                    vitorias + empates + derrotas,
                    vitorias,
                    empates,
                    derrotas,
                    golsPro,
                    golsContra,
                    ultimos);
        }
    }
}
