package br.com.gestaofutebol.carga.dominio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Uma sessão de treino de um atleta. {@code carga} é o número que a preparação física usa (ex.: PSE ×
 * minutos); o sistema não impõe fórmula. {@code pse} é o esforço percebido de 0 a 10, opcional.
 */
public record CargaTreino(
        UUID id,
        UUID clubeId,
        UUID atletaId,
        LocalDate data,
        int sessao,
        int minutos,
        BigDecimal carga,
        Integer pse,
        OrigemDaCarga origem) {

    public static final int SESSOES_POR_DIA = 3;
    public static final int MINUTOS_MAXIMOS = 600;
    public static final BigDecimal CARGA_MAXIMA = new BigDecimal("999999.99");
    public static final int PSE_MAXIMA = 10;

    public CargaTreino {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(clubeId, "clubeId");
        Objects.requireNonNull(atletaId, "atletaId");
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(origem, "origem");
        validar(sessao, minutos, carga, pse);
    }

    /** Mesmas regras do construtor, para quem quer só a mensagem (ex.: linha do CSV). */
    public static void validar(int sessao, int minutos, BigDecimal carga, Integer pse) {
        if (sessao < 1 || sessao > SESSOES_POR_DIA) {
            throw new IllegalArgumentException("a sessão vai de 1 a " + SESSOES_POR_DIA);
        }
        if (minutos < 1 || minutos > MINUTOS_MAXIMOS) {
            throw new IllegalArgumentException("os minutos vão de 1 a " + MINUTOS_MAXIMOS);
        }
        if (carga == null || carga.signum() < 0 || carga.compareTo(CARGA_MAXIMA) > 0) {
            throw new IllegalArgumentException("a carga vai de 0 a " + CARGA_MAXIMA.toPlainString());
        }
        if (carga.scale() > 2 && carga.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("a carga tem no máximo duas casas decimais");
        }
        if (pse != null && (pse < 0 || pse > PSE_MAXIMA)) {
            throw new IllegalArgumentException("o esforço percebido vai de 0 a " + PSE_MAXIMA);
        }
    }

    /** Treino não é lançado para o futuro. */
    public static void validarData(LocalDate data, LocalDate hoje) {
        if (data.isAfter(hoje)) {
            throw new IllegalArgumentException("a data do treino não pode ser no futuro");
        }
    }
}
