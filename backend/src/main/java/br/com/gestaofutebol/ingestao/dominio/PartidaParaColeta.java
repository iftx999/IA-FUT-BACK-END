package br.com.gestaofutebol.ingestao.dominio;

import java.time.Instant;
import java.util.UUID;

/**
 * Jogo do clube, visto pela ingestão: o que um conector precisa para buscar o adversário.
 *
 * @param agendada ainda não começou nem foi adiada (só ela tem coleta antes do jogo)
 * @param adiada não tem coleta depois do jogo, porque o jogo não aconteceu
 */
public record PartidaParaColeta(
        UUID id,
        Instant dataHora,
        UUID adversarioId,
        String adversarioNome,
        boolean mandante,
        boolean agendada,
        boolean adiada) {

    /** Partida agendada. */
    public PartidaParaColeta(UUID id, Instant dataHora, UUID adversarioId, String adversarioNome, boolean mandante) {
        this(id, dataHora, adversarioId, adversarioNome, mandante, true, false);
    }
}
