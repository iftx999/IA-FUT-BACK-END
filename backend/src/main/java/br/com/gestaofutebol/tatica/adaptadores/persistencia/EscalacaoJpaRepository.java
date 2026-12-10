package br.com.gestaofutebol.tatica.adaptadores.persistencia;

import br.com.gestaofutebol.tatica.dominio.Versao;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface EscalacaoJpaRepository extends JpaRepository<EscalacaoEntidade, UUID> {

    Optional<EscalacaoEntidade> findByClubeIdAndPartidaIdAndPrincipalTrue(UUID clubeId, UUID partidaId);

    List<EscalacaoEntidade> findByClubeIdAndPartidaIdOrderByVersao(UUID clubeId, UUID partidaId);

    /** Passo separado do {@link #marcarPrincipal}: o índice único não aceita duas principais nem por um instante. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE EscalacaoEntidade e SET e.principal = false"
            + " WHERE e.clubeId = :clubeId AND e.partidaId = :partidaId AND e.principal = true")
    void desmarcarPrincipal(@Param("clubeId") UUID clubeId, @Param("partidaId") UUID partidaId);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE EscalacaoEntidade e SET e.principal = true"
            + " WHERE e.clubeId = :clubeId AND e.partidaId = :partidaId AND e.versao = :versao")
    void marcarPrincipal(
            @Param("clubeId") UUID clubeId, @Param("partidaId") UUID partidaId, @Param("versao") Versao versao);

    @Query(value = """
                    SELECT e.* FROM escalacao e
                    JOIN partida p ON p.id = e.partida_id AND p.clube_id = e.clube_id
                    WHERE e.clube_id = :clubeId
                      AND e.principal
                      AND p.data_hora < (SELECT r.data_hora FROM partida r WHERE r.id = :partidaId AND r.clube_id = :clubeId)
                    ORDER BY p.data_hora DESC
                    LIMIT 1
                    """, nativeQuery = true)
    Optional<EscalacaoEntidade> anteriorA(@Param("clubeId") UUID clubeId, @Param("partidaId") UUID partidaId);
}
