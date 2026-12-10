package br.com.gestaofutebol.calendario.dominio;

import java.time.Instant;
import java.util.UUID;

/**
 * Evento de domínio: a partida foi encerrada pela primeira vez. Publicado uma única vez por partida,
 * mesmo que ela seja reaberta e encerrada de novo. A fase 3 dispara o relatório automático a partir dele.
 */
public record PartidaEncerrada(
        UUID partidaId,
        UUID clubeId,
        UUID competicaoId,
        UUID mandanteId,
        UUID visitanteId,
        Placar placar,
        Instant encerradaEm) {}
