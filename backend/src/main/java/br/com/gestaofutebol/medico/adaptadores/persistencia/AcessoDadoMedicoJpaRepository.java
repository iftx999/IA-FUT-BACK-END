package br.com.gestaofutebol.medico.adaptadores.persistencia;

import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

interface AcessoDadoMedicoJpaRepository extends JpaRepository<AcessoDadoMedicoEntidade, UUID> {

    Page<AcessoDadoMedicoEntidade> findByClubeId(UUID clubeId, Pageable pagina);

    Page<AcessoDadoMedicoEntidade> findByClubeIdAndAtletaId(UUID clubeId, UUID atletaId, Pageable pagina);
}
