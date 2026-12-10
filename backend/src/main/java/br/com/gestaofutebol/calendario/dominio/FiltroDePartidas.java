package br.com.gestaofutebol.calendario.dominio;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Filtro do calendário. {@code timeId} restringe aos jogos de um time (o do clube, no calendário do
 * clube). PROXIMAS: não encerradas, da mais próxima para a mais distante. PASSADAS: encerradas, da
 * mais recente para a mais antiga.
 */
public record FiltroDePartidas(Optional<UUID> competicaoId, Optional<UUID> timeId, Periodo periodo) {

    public enum Periodo {
        PROXIMAS,
        PASSADAS,
        TODAS
    }

    public FiltroDePartidas {
        Objects.requireNonNull(competicaoId, "competicaoId");
        Objects.requireNonNull(timeId, "timeId");
        Objects.requireNonNull(periodo, "periodo");
    }
}
