package br.com.gestaofutebol.fadiga.dominio;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Motor de fadiga por regras: avalia cada regra ativa do clube contra o histórico do atleta.
 *
 * <ol>
 *   <li>Sem regra ativa, ou atleta sem treino nem jogo no alcance das regras: {@code NAO_CALCULADO}.
 *   <li>Regras disparadas: o nível é o maior entre elas, e as do nível final viram motivos (uma por
 *       fator e janela, a de limite mais alto). Dado incompleto
 *       não impede o disparo (o indicador só pode ser maior), mas vira pendência.
 *   <li>Nenhuma disparada e todas avaliáveis: {@code BAIXA}, com os indicadores como motivo.
 *   <li>Nenhuma disparada e alguma sem dado completo (partida sem escalação, clube sem carga lançada na
 *       janela): {@code NAO_CALCULADO}, porque não dá para afirmar que está abaixo do limite.
 * </ol>
 *
 * Classe pura: sem banco, sem relógio. A janela de N dias vai de {@code referencia - (N - 1)} até a
 * {@code referencia}.
 */
public final class MotorDeFadiga {

    private MotorDeFadiga() {}

    private record Resultado(RegraDeFadiga regra, boolean disparou, String indicador, Optional<String> pendencia) {}

    public static AvaliacaoDeFadiga avaliar(List<RegraDeFadiga> regras, HistoricoDoAtleta historico) {
        List<RegraDeFadiga> ativas =
                regras.stream().filter(RegraDeFadiga::ativa).toList();
        if (ativas.isEmpty()) {
            return naoCalculado("Nenhuma regra de fadiga ativa no clube");
        }
        int alcance = ativas.stream().mapToInt(RegraDeFadiga::alcanceDias).max().orElse(1);
        LocalDate ref = historico.referencia();
        boolean temDado = historico.jogos().stream().anyMatch(j -> j.minutos() > 0 && naJanela(j.data(), ref, alcance))
                || historico.treinos().stream().anyMatch(t -> naJanela(t.data(), ref, alcance));
        if (!temDado) {
            return naoCalculado("Sem treinos nem jogos registrados nos últimos " + dias(alcance));
        }

        List<Resultado> resultados =
                ativas.stream().map(r -> avaliar(r, historico)).toList();
        Set<String> pendencias = new LinkedHashSet<>();
        resultados.forEach(r -> r.pendencia().ifPresent(pendencias::add));
        List<Resultado> disparadas = resultados.stream()
                .filter(Resultado::disparou)
                .sorted(Comparator.comparing((Resultado r) -> r.regra().nivel())
                        .thenComparing(r -> r.regra().limite())
                        .reversed())
                .toList();
        if (!disparadas.isEmpty()) {
            // Motivos: só as regras do nível final, uma por fator e janela (a de limite mais alto).
            NivelDeFadiga nivel = disparadas.getFirst().regra().nivel();
            record Fator(TipoDeRegra tipo, Integer janela) {}
            Set<Fator> vistos = new java.util.HashSet<>();
            List<String> motivos = disparadas.stream()
                    .filter(r -> r.regra().nivel() == nivel)
                    .filter(r ->
                            vistos.add(new Fator(r.regra().tipo(), r.regra().janelaDias())))
                    .map(r -> r.indicador() + " (" + rotuloDoLimite(r.regra()) + ")")
                    .toList();
            return new AvaliacaoDeFadiga(nivel, motivos, List.copyOf(pendencias));
        }
        if (!pendencias.isEmpty()) {
            return new AvaliacaoDeFadiga(NivelDeFadiga.NAO_CALCULADO, List.copyOf(pendencias), List.copyOf(pendencias));
        }
        Set<String> indicadores = new LinkedHashSet<>();
        resultados.forEach(r -> indicadores.add(r.indicador()));
        return new AvaliacaoDeFadiga(
                NivelDeFadiga.BAIXA, List.of("Abaixo dos limites: " + String.join("; ", indicadores)), List.of());
    }

    private static Resultado avaliar(RegraDeFadiga regra, HistoricoDoAtleta h) {
        LocalDate ref = h.referencia();
        return switch (regra.tipo()) {
            case MINUTOS_JOGADOS -> {
                int janela = regra.janelaDias();
                int minutos = h.jogos().stream()
                        .filter(j -> naJanela(j.data(), ref, janela))
                        .mapToInt(HistoricoDoAtleta.Jogo::minutos)
                        .sum();
                yield new Resultado(
                        regra,
                        atinge(BigDecimal.valueOf(minutos), regra.limite()),
                        minutos + " min jogados em " + dias(janela),
                        semEscalacao(h, janela));
            }
            case JOGOS_NA_JANELA -> {
                int janela = regra.janelaDias();
                long jogos = h.jogos().stream()
                        .filter(j -> j.minutos() > 0 && naJanela(j.data(), ref, janela))
                        .count();
                yield new Resultado(
                        regra,
                        atinge(BigDecimal.valueOf(jogos), regra.limite()),
                        (jogos == 1 ? "1 jogo" : jogos + " jogos") + " em " + dias(janela),
                        semEscalacao(h, janela));
            }
            case INTERVALO_CURTO -> {
                int minimo = regra.limite().intValue();
                Optional<LocalDate> ultimo = h.jogos().stream()
                        .filter(j -> j.minutos() > 0 && !j.data().isAfter(ref))
                        .map(HistoricoDoAtleta.Jogo::data)
                        .max(Comparator.naturalOrder());
                if (ultimo.isEmpty()) {
                    yield new Resultado(
                            regra, false, "nenhum jogo nos últimos " + dias(minimo), semEscalacao(h, minimo));
                }
                long intervalo = ChronoUnit.DAYS.between(ultimo.get(), ref);
                boolean disparou = intervalo < minimo;
                String texto = intervalo == 0
                        ? "jogou no próprio dia avaliado"
                        : "intervalo de " + dias(intervalo) + " desde o último jogo";
                // Partida sem escalação mais recente que o último jogo conhecido pode encurtar o intervalo.
                Optional<String> pendencia = disparou ? Optional.empty() : semEscalacao(h, minimo);
                yield new Resultado(regra, disparou, texto, pendencia);
            }
            case CARGA_DE_TREINO -> {
                int janela = regra.janelaDias();
                BigDecimal carga = h.treinos().stream()
                        .filter(t -> naJanela(t.data(), ref, janela))
                        .map(HistoricoDoAtleta.Treino::carga)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                boolean clubeLancou = h.diasComCargaNoClube().stream().anyMatch(d -> naJanela(d, ref, janela));
                yield new Resultado(
                        regra,
                        atinge(carga, regra.limite()),
                        "carga " + numero(carga) + " em " + dias(janela),
                        clubeLancou
                                ? Optional.empty()
                                : Optional.of(
                                        "Nenhuma carga de treino lançada pelo clube nos últimos " + dias(janela)));
            }
        };
    }

    private static Optional<String> semEscalacao(HistoricoDoAtleta h, int janela) {
        long n = h.partidasSemEscalacao().stream()
                .filter(d -> naJanela(d, h.referencia(), janela))
                .count();
        if (n == 0) {
            return Optional.empty();
        }
        return Optional.of(
                (n == 1 ? "1 partida" : n + " partidas") + " sem escalação salva nos últimos " + dias(janela));
    }

    private static boolean atinge(BigDecimal valor, BigDecimal limite) {
        return valor.compareTo(limite) >= 0;
    }

    static boolean naJanela(LocalDate data, LocalDate referencia, int janelaDias) {
        return !data.isAfter(referencia) && data.isAfter(referencia.minusDays(janelaDias));
    }

    private static String rotuloDoLimite(RegraDeFadiga regra) {
        return regra.tipo() == TipoDeRegra.INTERVALO_CURTO
                ? "mínimo: " + dias(regra.limite().longValue())
                : "limite: " + numero(regra.limite());
    }

    private static String dias(long n) {
        return n == 1 ? "1 dia" : n + " dias";
    }

    private static String numero(BigDecimal valor) {
        NumberFormat f = NumberFormat.getNumberInstance(Locale.forLanguageTag("pt-BR"));
        f.setMaximumFractionDigits(2);
        return f.format(valor);
    }

    private static AvaliacaoDeFadiga naoCalculado(String motivo) {
        return new AvaliacaoDeFadiga(NivelDeFadiga.NAO_CALCULADO, List.of(motivo), List.of());
    }
}
