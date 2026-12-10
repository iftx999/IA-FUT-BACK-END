package br.com.gestaofutebol.calendario.dominio;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface Competicoes {

    Optional<Competicao> porId(UUID clubeId, UUID id);

    List<Competicao> porIds(UUID clubeId, Collection<UUID> ids);

    /** Todas do clube, da temporada mais recente para a mais antiga e por nome. */
    List<Competicao> doClube(UUID clubeId);

    boolean existeOutraComNome(UUID clubeId, String nomeBusca, int temporada, UUID ignorarId);

    Competicao salvar(Competicao competicao);
}
