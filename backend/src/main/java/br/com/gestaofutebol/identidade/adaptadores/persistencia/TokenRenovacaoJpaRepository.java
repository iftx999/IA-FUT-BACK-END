package br.com.gestaofutebol.identidade.adaptadores.persistencia;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface TokenRenovacaoJpaRepository extends JpaRepository<TokenRenovacaoEntidade, UUID> {

    Optional<TokenRenovacaoEntidade> findByHash(String hash);

    @Modifying
    @Query("update TokenRenovacaoEntidade t set t.revogadoEm = :agora "
            + "where t.usuarioId = :usuarioId and t.revogadoEm is null")
    int revogarTodosDoUsuario(@Param("usuarioId") UUID usuarioId, @Param("agora") Instant agora);

    @Modifying
    @Query("delete from TokenRenovacaoEntidade t where t.expiraEm < :antesDe")
    int apagarVencidos(@Param("antesDe") Instant antesDe);
}
