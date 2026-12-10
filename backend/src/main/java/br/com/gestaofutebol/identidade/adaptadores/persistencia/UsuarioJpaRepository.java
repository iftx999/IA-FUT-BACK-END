package br.com.gestaofutebol.identidade.adaptadores.persistencia;

import br.com.gestaofutebol.identidade.dominio.Perfil;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

interface UsuarioJpaRepository extends JpaRepository<UsuarioEntidade, UUID> {

    Optional<UsuarioEntidade> findByIdAndClubeId(UUID id, UUID clubeId);

    Page<UsuarioEntidade> findAllByClubeId(UUID clubeId, Pageable pagina);

    List<UsuarioEntidade> findByClubeIdAndIdIn(UUID clubeId, Collection<UUID> ids);

    List<UsuarioEntidade> findByClubeIdAndAtivoTrueAndPerfilIn(UUID clubeId, Collection<Perfil> perfis);
}
