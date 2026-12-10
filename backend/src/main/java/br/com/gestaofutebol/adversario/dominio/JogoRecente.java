package br.com.gestaofutebol.adversario.dominio;

import java.time.Instant;
import java.util.UUID;

/**
 * Uma partida encerrada do adversário, do ponto de vista dele.
 *
 * @param mandante o adversário jogou em casa
 * @param oponenteId time que enfrentou
 * @param oponenteNome nome do time que enfrentou
 */
public record JogoRecente(
        UUID partidaId,
        Instant dataHora,
        boolean mandante,
        UUID oponenteId,
        String oponenteNome,
        int golsPro,
        int golsContra,
        Resultado resultado) {}
