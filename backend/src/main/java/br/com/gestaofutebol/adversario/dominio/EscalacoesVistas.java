package br.com.gestaofutebol.adversario.dominio;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** O que o monitor viu por último da escalação provável de cada partida (T029). */
public interface EscalacoesVistas {

    record Vista(int versao, EscalacaoProvavel.Resumo resumo) {}

    /** Serializa as comparações da mesma partida até o fim da transação. */
    void travar(UUID clubeId, UUID partidaId);

    Optional<Vista> ultima(UUID clubeId, UUID partidaId);

    void gravar(UUID clubeId, UUID partidaId, Vista vista, Instant quando);

    /** Clubes com jogo agendado pela frente. */
    List<UUID> clubesComJogo();
}
