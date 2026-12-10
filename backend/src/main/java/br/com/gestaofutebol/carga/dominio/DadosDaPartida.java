package br.com.gestaofutebol.carga.dominio;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * O que o cálculo de minutos precisa de uma partida do clube: escalação (se houver), duração gravada
 * (nula = padrão), substituições e expulsões com minuto.
 */
public record DadosDaPartida(
        UUID partidaId,
        Instant dataHora,
        String adversario,
        Situacao situacao,
        boolean comEscalacao,
        List<UUID> titulares,
        List<UUID> reservas,
        Integer duracao,
        List<Substituicao> substituicoes,
        Map<UUID, Integer> expulsoes) {

    public enum Situacao {
        AGENDADA,
        EM_ANDAMENTO,
        ENCERRADA,
        ADIADA
    }

    public DadosDaPartida {
        titulares = List.copyOf(titulares);
        reservas = List.copyOf(reservas);
        substituicoes = List.copyOf(substituicoes);
        expulsoes = Map.copyOf(expulsoes);
    }
}
