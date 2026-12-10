package br.com.gestaofutebol.calendario.dominio;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface Rodadas {

    Optional<Rodada> daCompeticao(UUID clubeId, UUID competicaoId, int numero);

    List<Rodada> porIds(UUID clubeId, Collection<UUID> ids);

    /** Rodadas da competição em ordem de número. */
    List<Rodada> todasDaCompeticao(UUID clubeId, UUID competicaoId);

    Rodada salvar(Rodada rodada);
}
