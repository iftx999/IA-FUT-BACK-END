package br.com.gestaofutebol.compartilhado.aplicacao;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Caixa de saída: eventos de integração gravados e ainda não confirmados pelo broker (ADR 0010). */
public interface SaidaDeEventos {

    record EventoGravado(UUID id, UUID clubeId, String nome, String conteudo) {}

    void gravar(EventoGravado evento, Instant agora);

    /** O evento, se ainda não foi publicado. */
    Optional<EventoGravado> pendente(UUID clubeId, UUID id);

    /** Eventos do clube gravados antes de {@code antesDe} e ainda não publicados, do mais antigo. */
    List<EventoGravado> pendentes(UUID clubeId, Instant antesDe);

    void marcarPublicado(UUID id, Instant agora);

    /** Clubes com evento pendente, sem contexto de clube (função do banco que só devolve ids). */
    List<UUID> clubesComPendentes(Instant antesDe);
}
