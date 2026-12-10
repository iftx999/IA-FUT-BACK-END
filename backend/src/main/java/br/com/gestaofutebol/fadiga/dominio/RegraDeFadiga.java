package br.com.gestaofutebol.fadiga.dominio;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Uma regra de fadiga do clube: quando o indicador do {@code tipo} atinge o {@code limite} dentro da
 * janela, o atleta fica no {@code nivel} (média ou alta). Regra inativa pode ficar sem limite, por
 * exemplo a de carga enquanto o clube não define o valor na unidade dele.
 *
 * @param janelaDias dias até a data avaliada, inclusive ela; nulo para {@link TipoDeRegra#INTERVALO_CURTO}
 */
public record RegraDeFadiga(
        TipoDeRegra tipo, Integer janelaDias, BigDecimal limite, NivelDeFadiga nivel, boolean ativa) {

    public static final int JANELA_MAXIMA_DIAS = 56;

    public RegraDeFadiga {
        Objects.requireNonNull(tipo, "tipo");
        Objects.requireNonNull(nivel, "nivel");
        if (!nivel.resultadoDeRegra()) {
            throw new IllegalArgumentException("o nível de uma regra é média ou alta");
        }
        if (tipo.usaJanela()) {
            if (janelaDias == null || janelaDias < 1 || janelaDias > JANELA_MAXIMA_DIAS) {
                throw new IllegalArgumentException("a janela vai de 1 a " + JANELA_MAXIMA_DIAS + " dias");
            }
        } else if (janelaDias != null) {
            throw new IllegalArgumentException("a regra de intervalo não usa janela");
        }
        if (limite == null) {
            if (ativa) {
                throw new IllegalArgumentException("regra ativa precisa de limite");
            }
        } else {
            if (limite.signum() <= 0 || limite.compareTo(tipo.limiteMaximo()) > 0) {
                throw new IllegalArgumentException("o limite vai de 1 a "
                        + tipo.limiteMaximo().stripTrailingZeros().toPlainString());
            }
            if (tipo.limiteInteiro() && limite.stripTrailingZeros().scale() > 0) {
                throw new IllegalArgumentException("o limite desta regra é um número inteiro");
            }
            if (limite.stripTrailingZeros().scale() > 2) {
                throw new IllegalArgumentException("o limite tem no máximo duas casas decimais");
            }
        }
    }

    /**
     * Dias olhados para trás a partir da data avaliada. O intervalo olha um dia além do mínimo, para ver
     * o jogo que fica exatamente no limite.
     */
    public int alcanceDias() {
        return tipo.usaJanela() ? janelaDias : limite == null ? 0 : limite.intValue() + 1;
    }
}
