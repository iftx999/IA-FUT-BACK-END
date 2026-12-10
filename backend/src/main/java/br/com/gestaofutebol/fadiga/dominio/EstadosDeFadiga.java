package br.com.gestaofutebol.fadiga.dominio;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Último nível conhecido de cada atleta, para o monitor saber quando o nível muda. */
public interface EstadosDeFadiga {

    Map<UUID, NivelDeFadiga> doClube(UUID clubeId);

    void salvar(UUID clubeId, UUID atletaId, NivelDeFadiga nivel, Instant desde);

    /** Uma reavaliação por clube de cada vez, mesmo com várias instâncias (até o fim da transação). */
    void travar(UUID clubeId);

    /** Clubes com atletas, sem contexto de clube (função do banco que só devolve ids). */
    List<UUID> clubesComAtletas();
}
