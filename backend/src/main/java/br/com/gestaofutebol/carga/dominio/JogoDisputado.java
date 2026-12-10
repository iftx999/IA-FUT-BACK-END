package br.com.gestaofutebol.carga.dominio;

import java.time.LocalDate;
import java.util.UUID;

/** Partida encerrada do clube com escalação registrada, vista por um atleta (0 minuto = não jogou). */
public record JogoDisputado(UUID partidaId, LocalDate data, int minutos) {

    public boolean jogou() {
        return minutos > 0;
    }
}
