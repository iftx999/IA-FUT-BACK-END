package br.com.gestaofutebol.ingestao.dominio;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PartidasParaColetas {

    /**
     * Partidas do clube com início em ({@code de}, {@code ate}], em qualquer situação: o plano decide
     * quais janelas valem (antes do jogo, só agendada; depois, só a que não foi adiada).
     */
    List<PartidaParaColeta> comInicioEntre(UUID clubeId, Instant de, Instant ate);

    /** A partida do clube, em qualquer situação (para reexecutar uma coleta). */
    Optional<PartidaParaColeta> porId(UUID clubeId, UUID partidaId);
}
