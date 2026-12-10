package br.com.gestaofutebol.calendario.aplicacao;

import java.time.Instant;
import java.util.UUID;

/** Dados para lançar ou editar uma partida. {@code descricaoRodada} é opcional. */
public record DadosDaPartida(
        UUID competicaoId,
        int numeroRodada,
        String descricaoRodada,
        Instant dataHora,
        UUID mandanteId,
        UUID visitanteId) {}
