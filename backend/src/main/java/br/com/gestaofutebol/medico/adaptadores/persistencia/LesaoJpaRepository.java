package br.com.gestaofutebol.medico.adaptadores.persistencia;

import br.com.gestaofutebol.medico.dominio.SituacaoLesao;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

interface LesaoJpaRepository extends JpaRepository<LesaoEntidade, UUID> {

    Optional<LesaoEntidade> findByIdAndClubeId(UUID id, UUID clubeId);

    List<LesaoEntidade> findByClubeIdAndAtletaIdOrderByDataDescCriadoEmDesc(UUID clubeId, UUID atletaId);

    Page<LesaoEntidade> findByClubeIdAndSituacaoIn(UUID clubeId, Collection<SituacaoLesao> situacoes, Pageable pagina);

    List<LesaoEntidade> findByClubeIdAndAtletaIdInAndSituacaoNot(
            UUID clubeId, Collection<UUID> atletaIds, SituacaoLesao situacao);

    List<LesaoEntidade> findByClubeIdAndSituacaoNot(UUID clubeId, SituacaoLesao situacao);
}
