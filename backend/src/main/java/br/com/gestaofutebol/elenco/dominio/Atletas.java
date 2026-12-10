package br.com.gestaofutebol.elenco.dominio;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Porta de persistência do elenco. Sempre restrita ao clube informado (além da RLS). */
public interface Atletas {

    Optional<Atleta> porId(UUID clubeId, UUID id);

    /**
     * Atletas do clube que atendem aos filtros de banco (nome, posição, ativo), em ordem de nome. O
     * filtro de status é aplicado depois, porque o status é derivado.
     */
    List<Atleta> buscar(UUID clubeId, FiltroDeAtletas filtro);

    List<Atleta> porIds(UUID clubeId, Collection<UUID> ids);

    Atleta salvar(Atleta atleta);
}
