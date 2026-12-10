package br.com.gestaofutebol.elenco.adaptadores.persistencia;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface AtletaJpaRepository extends JpaRepository<AtletaEntidade, UUID>, JpaSpecificationExecutor<AtletaEntidade> {

    Optional<AtletaEntidade> findByIdAndClubeId(UUID id, UUID clubeId);

    List<AtletaEntidade> findByClubeIdAndIdIn(UUID clubeId, Collection<UUID> ids);
}
