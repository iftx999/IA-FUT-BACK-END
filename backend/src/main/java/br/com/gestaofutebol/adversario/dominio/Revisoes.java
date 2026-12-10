package br.com.gestaofutebol.adversario.dominio;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

/**
 * Revisões do relatório antes do jogo (T026): uma por marco (48 h, 24 h e 2 h antes, por padrão). Só
 * entram os marcos que ainda vão chegar quando o relatório inicial sai; os que já passaram ficam
 * cobertos por ele. Puro.
 */
public final class Revisoes {

    private Revisoes() {}

    /** @return os marcos ainda por vir, do mais distante do jogo para o mais próximo */
    public static List<Duration> agendaveis(Instant inicioDoJogo, List<Duration> marcos, Instant agora) {
        return marcos.stream()
                .filter(m -> !m.isNegative() && !m.isZero())
                .distinct()
                .filter(m -> inicioDoJogo.minus(m).isAfter(agora))
                .sorted(Comparator.reverseOrder())
                .toList();
    }

    /** Quando a revisão do marco roda: o marco mais a espera pela coleta dele. */
    public static Instant quando(Instant inicioDoJogo, Duration marco, Duration espera) {
        return inicioDoJogo.minus(marco).plus(espera);
    }

    /** "48 h", "2 h", "30 min". */
    public static String rotulo(Duration marco) {
        long minutos = marco.toMinutes();
        return minutos % 60 == 0 ? (minutos / 60) + " h" : minutos + " min";
    }
}
