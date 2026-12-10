package br.com.gestaofutebol.compartilhado.aplicacao;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.stereotype.Component;

/** Data de hoje no fuso dos clubes (Brasileirão). Instantes técnicos seguem em UTC. */
@Component
public class Calendario {

    public static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    private final Clock relogio;

    public Calendario(Clock relogio) {
        this.relogio = relogio;
    }

    public LocalDate hoje() {
        return LocalDate.now(relogio.withZone(FUSO));
    }
}
