package br.com.gestaofutebol.calendario.adaptadores.persistencia;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface RodadaJpaRepository extends JpaRepository<RodadaEntidade, UUID> {

    Optional<RodadaEntidade> findByClubeIdAndCompeticaoIdAndNumero(UUID clubeId, UUID competicaoId, int numero);

    Optional<RodadaEntidade> findByIdAndClubeId(UUID id, UUID clubeId);

    List<RodadaEntidade> findByClubeIdAndIdIn(UUID clubeId, Collection<UUID> ids);

    List<RodadaEntidade> findByClubeIdAndCompeticaoIdOrderByNumero(UUID clubeId, UUID competicaoId);
}
