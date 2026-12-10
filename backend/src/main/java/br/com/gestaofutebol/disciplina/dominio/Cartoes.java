package br.com.gestaofutebol.disciplina.dominio;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Porta de persistência dos cartões. Sempre restrita ao clube informado (além da RLS). */
public interface Cartoes {

    Optional<Cartao> porId(UUID clubeId, UUID id);

    /** Em ordem de minuto (sem minuto por último) e de registro. */
    List<Cartao> daPartida(UUID clubeId, UUID partidaId);

    List<Cartao> dasCompeticoes(UUID clubeId, Collection<UUID> competicaoIds);

    List<Cartao> doAtleta(UUID clubeId, UUID atletaId);

    Cartao salvar(Cartao cartao);

    void remover(Cartao cartao);
}
