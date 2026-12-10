package br.com.gestaofutebol.medico.adaptadores.persistencia;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface TratamentoJpaRepository extends JpaRepository<TratamentoEntidade, UUID> {

    Optional<TratamentoEntidade> findByIdAndClubeId(UUID id, UUID clubeId);

    List<TratamentoEntidade> findByClubeIdAndLesaoIdInOrderByInicioAscCriadoEmAsc(
            UUID clubeId, Collection<UUID> lesaoIds);
}
