package br.com.gestaofutebol.disciplina.adaptadores.persistencia;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface CartaoJpaRepository extends JpaRepository<CartaoEntidade, UUID> {

    Optional<CartaoEntidade> findByIdAndClubeId(UUID id, UUID clubeId);

    @Query("""
            select c from CartaoEntidade c
            where c.clubeId = :clubeId and c.partidaId = :partidaId
            order by c.minuto asc nulls last, c.criadoEm asc
            """)
    List<CartaoEntidade> daPartida(UUID clubeId, UUID partidaId);

    List<CartaoEntidade> findByClubeIdAndCompeticaoIdIn(UUID clubeId, Collection<UUID> competicaoIds);

    List<CartaoEntidade> findByClubeIdAndAtletaIdOrderByCriadoEmDesc(UUID clubeId, UUID atletaId);
}
