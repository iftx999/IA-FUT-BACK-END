package br.com.gestaofutebol.clube.adaptadores.web;

import br.com.gestaofutebol.clube.dominio.Time;
import java.util.UUID;

/** Time (global): usado no clube, nos adversários e nas partidas. */
public record TimeResposta(UUID id, String nome, String sigla) {

    public static TimeResposta de(Time t) {
        return new TimeResposta(t.id(), t.nome(), t.sigla());
    }
}
