package br.com.gestaofutebol.alertas.adaptadores.persistencia;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface NotificacaoJpaRepository extends JpaRepository<NotificacaoEntidade, UUID> {

    @Query("select n.usuarioId from NotificacaoEntidade n where n.clubeId = :clubeId and n.chave = :chave")
    List<UUID> usuariosComChave(@Param("clubeId") UUID clubeId, @Param("chave") String chave);

    Page<NotificacaoEntidade> findByClubeIdAndUsuarioIdAndPainelTrue(UUID clubeId, UUID usuarioId, Pageable pagina);

    Page<NotificacaoEntidade> findByClubeIdAndUsuarioIdAndPainelTrueAndLidaEmIsNull(
            UUID clubeId, UUID usuarioId, Pageable pagina);

    long countByClubeIdAndUsuarioIdAndPainelTrueAndLidaEmIsNull(UUID clubeId, UUID usuarioId);

    Optional<NotificacaoEntidade> findByIdAndClubeIdAndUsuarioId(UUID id, UUID clubeId, UUID usuarioId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update NotificacaoEntidade n set n.lidaEm = :quando
            where n.id = :id and n.clubeId = :clubeId and n.usuarioId = :usuarioId and n.lidaEm is null""")
    int marcarLida(
            @Param("clubeId") UUID clubeId,
            @Param("usuarioId") UUID usuarioId,
            @Param("id") UUID id,
            @Param("quando") Instant quando);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update NotificacaoEntidade n set n.lidaEm = :quando
            where n.clubeId = :clubeId and n.usuarioId = :usuarioId and n.painel = true and n.lidaEm is null""")
    int marcarTodasLidas(
            @Param("clubeId") UUID clubeId, @Param("usuarioId") UUID usuarioId, @Param("quando") Instant quando);

    Optional<NotificacaoEntidade> findByIdAndClubeId(UUID id, UUID clubeId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update NotificacaoEntidade n set n.painel = true where n.id = :id and n.clubeId = :clubeId")
    int mostrarNoPainel(@Param("clubeId") UUID clubeId, @Param("id") UUID id);

    /** Trava as linhas: dois despachos ao mesmo tempo não mandam o mesmo e-mail. */
    @Query(value = """
                    SELECT * FROM notificacao
                    WHERE clube_id = :clubeId AND email_enviado_em IS NULL
                      AND email_enviar_em <= :agora AND email_tentativas < :maximo
                    ORDER BY usuario_id, criada_em
                    FOR UPDATE SKIP LOCKED
                    """, nativeQuery = true)
    List<NotificacaoEntidade> emailsDevidos(
            @Param("clubeId") UUID clubeId, @Param("agora") Instant agora, @Param("maximo") int maximo);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update NotificacaoEntidade n set n.emailEnviadoEm = :quando where n.id in :ids")
    int marcarEmailEnviado(@Param("ids") Collection<UUID> ids, @Param("quando") Instant quando);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update NotificacaoEntidade n set n.emailTentativas = n.emailTentativas + 1 where n.id in :ids")
    int registrarFalha(@Param("ids") Collection<UUID> ids);
}
