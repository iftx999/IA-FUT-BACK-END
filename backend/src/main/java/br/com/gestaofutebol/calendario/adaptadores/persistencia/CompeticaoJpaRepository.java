package br.com.gestaofutebol.calendario.adaptadores.persistencia;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface CompeticaoJpaRepository extends JpaRepository<CompeticaoEntidade, UUID> {

    Optional<CompeticaoEntidade> findByIdAndClubeId(UUID id, UUID clubeId);

    List<CompeticaoEntidade> findByClubeIdAndIdIn(UUID clubeId, Collection<UUID> ids);

    List<CompeticaoEntidade> findByClubeIdOrderByTemporadaDescNomeBuscaAsc(UUID clubeId);

    boolean existsByClubeIdAndNomeBuscaAndTemporadaAndIdNot(UUID clubeId, String nomeBusca, int temporada, UUID id);
}
