package br.com.gestaofutebol.carga.dominio;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Minutos jogados numa partida, derivados da escalação, das substituições e das expulsões. Titular
 * entra no minuto 0; quem sai (substituído ou expulso) para de contar naquele minuto; quem fica vai
 * até o fim ({@code duracao}). Reserva que não entrou não aparece.
 *
 * <p>Regras checadas: quem sai está em campo no minuto, quem entra é reserva e ainda não jogou (no
 * futebol não há volta), minuto dentro da duração e no máximo {@code maximoDeSubstituicoes}.
 * Expulsão sem minuto informado não entra no cálculo.
 */
public final class Minutagem {

    public static final int DURACAO_MAXIMA = 150;

    private final List<Participacao> participacoes;
    private final int duracao;
    private final List<Substituicao> substituicoes;

    private Minutagem(List<Participacao> participacoes, int duracao, List<Substituicao> substituicoes) {
        this.participacoes = List.copyOf(participacoes);
        this.duracao = duracao;
        this.substituicoes = List.copyOf(substituicoes);
    }

    /**
     * @param expulsoes minuto da expulsão por atleta (vermelho com minuto informado)
     */
    public static Minutagem calcular(
            List<UUID> titulares,
            List<UUID> reservas,
            int duracao,
            List<Substituicao> substituicoes,
            Map<UUID, Integer> expulsoes,
            int maximoDeSubstituicoes) {
        Objects.requireNonNull(titulares, "titulares");
        Objects.requireNonNull(reservas, "reservas");
        Objects.requireNonNull(substituicoes, "substituicoes");
        Objects.requireNonNull(expulsoes, "expulsoes");
        if (duracao < 1 || duracao > DURACAO_MAXIMA) {
            throw new IllegalArgumentException("a duração da partida vai de 1 a " + DURACAO_MAXIMA + " minutos");
        }
        if (substituicoes.size() > maximoDeSubstituicoes) {
            throw new IllegalArgumentException("no máximo " + maximoDeSubstituicoes + " substituições por partida");
        }
        Set<UUID> banco = new HashSet<>(reservas);
        Map<UUID, int[]> emCampo = new LinkedHashMap<>();
        Map<UUID, Participacao> encerradas = new LinkedHashMap<>();
        Map<UUID, Boolean> titularidade = new LinkedHashMap<>();
        Set<UUID> jaEntraram = new HashSet<>();
        for (UUID t : titulares) {
            emCampo.put(t, new int[] {0});
            titularidade.put(t, true);
        }

        List<Substituicao> ordenadas = substituicoes.stream()
                .sorted(Comparator.comparingInt(Substituicao::minuto))
                .toList();
        // Expulsões e substituições na ordem do tempo; no mesmo minuto, a expulsão vem antes.
        List<Object> linhaDoTempo = new ArrayList<>();
        expulsoes.entrySet().stream()
                .filter(e -> e.getValue() != null)
                .sorted(Map.Entry.comparingByValue())
                .forEach(linhaDoTempo::add);
        linhaDoTempo.addAll(ordenadas);
        linhaDoTempo.sort(
                Comparator.comparingInt(Minutagem::minutoDe).thenComparing(e -> e instanceof Substituicao ? 1 : 0));

        for (Object evento : linhaDoTempo) {
            if (evento instanceof Substituicao s) {
                if (s.minuto() > duracao) {
                    throw new IllegalArgumentException(
                            "substituição no minuto " + s.minuto() + " depois do fim da partida (" + duracao + ")");
                }
                if (!emCampo.containsKey(s.saiId())) {
                    throw new IllegalArgumentException(
                            "no minuto " + s.minuto() + " o atleta que sai não está em campo");
                }
                if (!banco.contains(s.entraId())) {
                    throw new IllegalArgumentException("só entra quem está entre os reservas da escalação");
                }
                if (!jaEntraram.add(s.entraId())) {
                    throw new IllegalArgumentException("um reserva só entra uma vez");
                }
                int entrada = emCampo.remove(s.saiId())[0];
                encerradas.put(
                        s.saiId(),
                        new Participacao(s.saiId(), titularidade.get(s.saiId()), entrada, s.minuto(), false));
                emCampo.put(s.entraId(), new int[] {s.minuto()});
                titularidade.put(s.entraId(), false);
            } else {
                @SuppressWarnings("unchecked")
                var expulsao = (Map.Entry<UUID, Integer>) evento;
                int[] entrada = emCampo.remove(expulsao.getKey());
                if (entrada != null) {
                    int saida = Math.min(expulsao.getValue(), duracao);
                    encerradas.put(
                            expulsao.getKey(),
                            new Participacao(
                                    expulsao.getKey(),
                                    titularidade.get(expulsao.getKey()),
                                    entrada[0],
                                    Math.max(saida, entrada[0]),
                                    true));
                }
            }
        }
        emCampo.forEach((atleta, entrada) ->
                encerradas.put(atleta, new Participacao(atleta, titularidade.get(atleta), entrada[0], duracao, false)));

        List<Participacao> todas = new ArrayList<>(encerradas.values());
        todas.sort(Comparator.comparing((Participacao p) -> !p.titular())
                .thenComparingInt(Participacao::entrada)
                .thenComparing(p -> titulares.indexOf(p.atletaId())));
        return new Minutagem(todas, duracao, ordenadas);
    }

    private static int minutoDe(Object evento) {
        if (evento instanceof Substituicao s) {
            return s.minuto();
        }
        @SuppressWarnings("unchecked")
        var expulsao = (Map.Entry<UUID, Integer>) evento;
        return expulsao.getValue();
    }

    public List<Participacao> participacoes() {
        return participacoes;
    }

    public int duracao() {
        return duracao;
    }

    public List<Substituicao> substituicoes() {
        return substituicoes;
    }

    public int minutosDe(UUID atletaId) {
        return participacoes.stream()
                .filter(p -> p.atletaId().equals(atletaId))
                .mapToInt(Participacao::minutos)
                .findFirst()
                .orElse(0);
    }
}
