package br.com.gestaofutebol.medico.dominio;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Porta de persistência dos tratamentos. Sempre restrita ao clube informado (além da RLS). */
public interface Tratamentos {

    Optional<Tratamento> porId(UUID clubeId, UUID id);

    /** Tratamentos das lesões informadas, por início. */
    List<Tratamento> dasLesoes(UUID clubeId, Collection<UUID> lesaoIds);

    Tratamento salvar(Tratamento tratamento);
}
