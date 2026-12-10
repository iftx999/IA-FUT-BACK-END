package br.com.gestaofutebol.calendario.adaptadores.persistencia;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface PartidaJpaRepository extends JpaRepository<PartidaEntidade, UUID>, JpaSpecificationExecutor<PartidaEntidade> {

    Optional<PartidaEntidade> findByIdAndClubeId(UUID id, UUID clubeId);

    List<PartidaEntidade> findByClubeIdAndIdIn(UUID clubeId, Collection<UUID> ids);
}
