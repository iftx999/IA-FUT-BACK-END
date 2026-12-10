package br.com.gestaofutebol.elenco.adaptadores.persistencia;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface ContratoJpaRepository extends JpaRepository<ContratoEntidade, UUID> {

    Optional<ContratoEntidade> findByAtletaIdAndClubeId(UUID atletaId, UUID clubeId);
}
