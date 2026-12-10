package br.com.gestaofutebol.ingestao.dominio;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/** Uma coleta prevista: a partida e a antecedência (ex.: 24 h antes). */
public record JanelaDeColeta(PartidaParaColeta partida, Duration antecedencia) {

    public JanelaDeColeta {
        Objects.requireNonNull(partida, "partida");
        Objects.requireNonNull(antecedencia, "antecedencia");
    }

    public Instant momento() {
        return partida.dataHora().minus(antecedencia);
    }

    /** "2 h antes do jogo", "30 min antes do jogo", "3 h depois do início". */
    public static String descrever(Duration antecedencia) {
        Duration d = antecedencia.abs();
        String quanto = d.toMinutesPart() == 0 ? d.toHours() + " h" : d.toMinutes() + " min";
        return quanto + (antecedencia.isNegative() ? " depois do início" : " antes do jogo");
    }
}
