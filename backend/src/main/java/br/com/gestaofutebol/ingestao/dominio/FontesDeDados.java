package br.com.gestaofutebol.ingestao.dominio;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface FontesDeDados {

    List<FonteDados> doClube(UUID clubeId);

    List<FonteDados> ativas(UUID clubeId);

    Optional<FonteDados> porId(UUID clubeId, UUID id);

    FonteDados salvar(FonteDados fonte);

    /** Quem adicionou a fonte e quando confirmou o direito de coletar dela (T020). */
    void registrarInclusao(UUID clubeId, UUID fonteId, UUID usuarioId, Instant em);

    /** Inclusões registradas das fontes do clube, por fonte (as anteriores à T020 não têm). */
    Map<UUID, Inclusao> inclusoes(UUID clubeId);

    record Inclusao(UUID usuarioId, String usuario, Instant em) {}
}
