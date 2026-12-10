package br.com.gestaofutebol.ingestao.dominio;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Fonte externa do catálogo do clube. {@code conector} diz qual implementação de {@link
 * ConectorDeFonte} busca o dado. {@code antecedencias} são os horários de coleta relativos ao início
 * do jogo (ex.: 48 h, 24 h e 2 h antes): mudá-los é dado, não código. Valor negativo é depois do início
 * (ex.: -3 h), para buscar o resultado (T015).
 */
public record FonteDados(
        UUID id,
        UUID clubeId,
        String nome,
        TipoDeFonte tipo,
        String url,
        String conector,
        BigDecimal pesoDeConfianca,
        ModoDeUso modoDeUso,
        boolean ativa,
        List<Duration> antecedencias) {

    public static final int MAXIMO_DE_ANTECEDENCIAS = 10;
    /** Coletar mais de 30 dias antes do jogo não faz sentido para informação de adversário. */
    public static final Duration ANTECEDENCIA_MAXIMA = Duration.ofDays(30);
    /** Depois de 7 dias o resultado já está consolidado na fonte; coletar mais tarde não muda nada. */
    public static final Duration APOS_O_JOGO_MAXIMO = Duration.ofDays(7);

    public FonteDados {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(clubeId, "clubeId");
        Objects.requireNonNull(tipo, "tipo");
        Objects.requireNonNull(modoDeUso, "modoDeUso");
        if (nome == null || nome.isBlank()) {
            throw new IllegalArgumentException("a fonte precisa de um nome");
        }
        if (conector == null || conector.isBlank()) {
            throw new IllegalArgumentException("a fonte precisa de um conector");
        }
        Objects.requireNonNull(pesoDeConfianca, "pesoDeConfianca");
        if (pesoDeConfianca.compareTo(BigDecimal.ZERO) < 0 || pesoDeConfianca.compareTo(BigDecimal.ONE) > 0) {
            throw new IllegalArgumentException("o peso de confiança vai de 0 a 1");
        }
        antecedencias = validar(antecedencias);
        nome = nome.trim();
    }

    /** Ordena do mais cedo (maior antecedência) para o mais tarde (o mais longe depois do jogo). */
    private static List<Duration> validar(List<Duration> antecedencias) {
        Objects.requireNonNull(antecedencias, "antecedencias");
        if (antecedencias.size() > MAXIMO_DE_ANTECEDENCIAS) {
            throw new IllegalArgumentException(
                    "no máximo " + MAXIMO_DE_ANTECEDENCIAS + " horários de coleta por fonte");
        }
        var vistas = new HashSet<Duration>();
        for (Duration d : antecedencias) {
            if (d == null || d.isZero()) {
                throw new IllegalArgumentException("o horário de coleta precisa ser antes ou depois do início do jogo");
            }
            if (d.isNegative() && d.negated().compareTo(APOS_O_JOGO_MAXIMO) > 0) {
                throw new IllegalArgumentException("o horário de coleta pode ser no máximo 7 dias depois do jogo");
            }
            if (d.compareTo(ANTECEDENCIA_MAXIMA) > 0) {
                throw new IllegalArgumentException("o horário de coleta pode ser no máximo 30 dias antes do jogo");
            }
            if (!vistas.add(d)) {
                throw new IllegalArgumentException("horário de coleta repetido: " + d.toMinutes() + " min");
            }
        }
        return antecedencias.stream().sorted(Comparator.reverseOrder()).toList();
    }

    public FonteDados comAntecedencias(List<Duration> novas) {
        return new FonteDados(id, clubeId, nome, tipo, url, conector, pesoDeConfianca, modoDeUso, ativa, novas);
    }

    public FonteDados comAtiva(boolean novaSituacao) {
        return new FonteDados(
                id, clubeId, nome, tipo, url, conector, pesoDeConfianca, modoDeUso, novaSituacao, antecedencias);
    }

    /** Maior antecedência antes do jogo; zero se a fonte só coleta depois do jogo. */
    public Duration maiorAntecedencia() {
        return antecedencias.isEmpty() || antecedencias.getFirst().isNegative()
                ? Duration.ZERO
                : antecedencias.getFirst();
    }

    /** Até quanto tempo depois do início a fonte ainda coleta; zero se só coleta antes. */
    public Duration maiorEsperaAposOJogo() {
        return antecedencias.isEmpty() || !antecedencias.getLast().isNegative()
                ? Duration.ZERO
                : antecedencias.getLast().negated();
    }
}
