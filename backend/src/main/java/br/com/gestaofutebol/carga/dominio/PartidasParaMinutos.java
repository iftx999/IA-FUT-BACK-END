package br.com.gestaofutebol.carga.dominio;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PartidasParaMinutos {

    /** Partida do clube (o time do clube joga nela). */
    Optional<DadosDaPartida> daPartida(UUID clubeId, UUID partidaId);

    /** Partidas encerradas do clube, com escalação, com início em [de, ate). */
    List<DadosDaPartida> encerradasComEscalacao(UUID clubeId, Instant de, Instant ate);

    /** Início das partidas encerradas do clube <b>sem</b> escalação, em [de, ate): minutos desconhecidos. */
    List<Instant> encerradasSemEscalacao(UUID clubeId, Instant de, Instant ate);

    void salvarMinutagem(UUID clubeId, UUID partidaId, int duracao, List<Substituicao> substituicoes);
}
