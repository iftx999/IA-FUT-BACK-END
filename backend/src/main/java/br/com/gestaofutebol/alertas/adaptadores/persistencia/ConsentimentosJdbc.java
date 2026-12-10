package br.com.gestaofutebol.alertas.adaptadores.persistencia;

import br.com.gestaofutebol.alertas.adaptadores.whatsapp.CifraDeTelefone;
import br.com.gestaofutebol.alertas.dominio.whatsapp.Consentimento;
import br.com.gestaofutebol.alertas.dominio.whatsapp.Consentimentos;
import br.com.gestaofutebol.alertas.dominio.whatsapp.Telefone;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Consentimentos do WhatsApp. O número entra e sai do banco cifrado. */
@Repository
class ConsentimentosJdbc implements Consentimentos {

    private static final String ABERTO =
            "SELECT * FROM whatsapp_consentimento WHERE clube_id = :clube AND usuario_id = :usuario"
                    + " AND encerrado_em IS NULL AND confirmado_em IS ";

    private static final String ENCERRAR =
            "UPDATE whatsapp_consentimento SET encerrado_em = :quando, encerrado_por = :por, telefone_cifrado = NULL,"
                    + " telefone_indice = NULL WHERE clube_id = :clube AND encerrado_em IS NULL AND ";

    private final NamedParameterJdbcTemplate jdbc;
    private final CifraDeTelefone cifra;

    ConsentimentosJdbc(NamedParameterJdbcTemplate jdbc, CifraDeTelefone cifra) {
        this.jdbc = jdbc;
        this.cifra = cifra;
    }

    @Override
    public void criar(Consentimento c) {
        jdbc.update(
                "INSERT INTO whatsapp_consentimento (id, clube_id, usuario_id, telefone_cifrado, telefone_indice,"
                        + " telefone_final, origem, termo_versao, pedido_em, codigo_resumo, codigo_expira_em)"
                        + " VALUES (:id, :clube, :usuario, :cifrado, :indice, :final, 'TELA_DE_PREFERENCIAS', :termo,"
                        + " :pedido, :resumo, :expira)",
                new MapSqlParameterSource("id", c.id())
                        .addValue("clube", c.clubeId())
                        .addValue("usuario", c.usuarioId())
                        .addValue("cifrado", cifra.cifrar(c.telefone(), c.id()))
                        .addValue("indice", cifra.indice(c.telefone()))
                        .addValue("final", c.ultimosDigitos())
                        .addValue("termo", c.termoVersao())
                        .addValue("pedido", Timestamp.from(c.pedidoEm()))
                        .addValue("resumo", c.codigoResumo())
                        .addValue("expira", Timestamp.from(c.codigoExpiraEm())));
    }

    @Override
    public Optional<Consentimento> ativo(UUID clubeId, UUID usuarioId) {
        return um(ABERTO + "NOT NULL", clubeId, usuarioId);
    }

    @Override
    public Optional<Consentimento> ativoParaEnvio(UUID clubeId, UUID usuarioId) {
        return um(ABERTO + "NOT NULL FOR SHARE", clubeId, usuarioId);
    }

    @Override
    public Optional<Consentimento> pendente(UUID clubeId, UUID usuarioId) {
        return um(ABERTO + "NULL FOR UPDATE", clubeId, usuarioId);
    }

    @Override
    public Set<UUID> comAtivo(UUID clubeId, Collection<UUID> usuarioIds) {
        if (usuarioIds.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(jdbc.queryForList(
                "SELECT usuario_id FROM whatsapp_consentimento WHERE clube_id = :clube AND usuario_id IN (:ids)"
                        + " AND encerrado_em IS NULL AND confirmado_em IS NOT NULL",
                new MapSqlParameterSource("clube", clubeId).addValue("ids", usuarioIds),
                UUID.class));
    }

    @Override
    public int pedidosDesde(UUID clubeId, UUID usuarioId, Instant desde) {
        Integer total = jdbc.queryForObject(
                "SELECT count(*) FROM whatsapp_consentimento WHERE clube_id = :clube AND usuario_id = :usuario"
                        + " AND pedido_em > :desde",
                new MapSqlParameterSource("clube", clubeId)
                        .addValue("usuario", usuarioId)
                        .addValue("desde", Timestamp.from(desde)),
                Integer.class);
        return total == null ? 0 : total;
    }

    @Override
    public void registrarTentativa(UUID clubeId, UUID id) {
        jdbc.update(
                "UPDATE whatsapp_consentimento SET codigo_tentativas = codigo_tentativas + 1"
                        + " WHERE clube_id = :clube AND id = :id",
                new MapSqlParameterSource("clube", clubeId).addValue("id", id));
    }

    @Override
    public void confirmar(UUID clubeId, UUID id, Instant quando) {
        jdbc.update(
                "UPDATE whatsapp_consentimento SET confirmado_em = :quando WHERE clube_id = :clube AND id = :id",
                new MapSqlParameterSource("clube", clubeId)
                        .addValue("id", id)
                        .addValue("quando", Timestamp.from(quando)));
    }

    @Override
    public void encerrar(UUID clubeId, UUID id, Consentimento.Encerramento por, Instant quando) {
        jdbc.update(ENCERRAR + "id = :id", encerramento(clubeId, por, quando).addValue("id", id));
    }

    @Override
    public int encerrarDoUsuario(UUID clubeId, UUID usuarioId, Consentimento.Encerramento por, Instant quando) {
        return jdbc.update(
                ENCERRAR + "usuario_id = :usuario",
                encerramento(clubeId, por, quando).addValue("usuario", usuarioId));
    }

    @Override
    public int encerrarDoTelefone(UUID clubeId, Telefone telefone, Consentimento.Encerramento por, Instant quando) {
        return jdbc.update(
                ENCERRAR + "telefone_indice = :indice",
                encerramento(clubeId, por, quando).addValue("indice", cifra.indice(telefone)));
    }

    @Override
    public List<UUID> clubesDoTelefone(Telefone telefone) {
        return jdbc.queryForList(
                "SELECT * FROM whatsapp_clubes_do_telefone(:indice)",
                new MapSqlParameterSource("indice", cifra.indice(telefone)),
                UUID.class);
    }

    private static MapSqlParameterSource encerramento(UUID clubeId, Consentimento.Encerramento por, Instant quando) {
        return new MapSqlParameterSource("clube", clubeId)
                .addValue("por", por.name())
                .addValue("quando", Timestamp.from(quando));
    }

    private Optional<Consentimento> um(String sql, UUID clubeId, UUID usuarioId) {
        return jdbc
                .query(
                        sql,
                        new MapSqlParameterSource("clube", clubeId).addValue("usuario", usuarioId),
                        (rs, i) -> ler(rs))
                .stream()
                .findFirst();
    }

    private Consentimento ler(ResultSet rs) throws SQLException {
        UUID id = rs.getObject("id", UUID.class);
        Timestamp confirmado = rs.getTimestamp("confirmado_em");
        return new Consentimento(
                id,
                rs.getObject("clube_id", UUID.class),
                rs.getObject("usuario_id", UUID.class),
                cifra.abrir(rs.getBytes("telefone_cifrado"), id),
                rs.getString("telefone_final"),
                rs.getInt("termo_versao"),
                rs.getTimestamp("pedido_em").toInstant(),
                rs.getString("codigo_resumo"),
                rs.getTimestamp("codigo_expira_em").toInstant(),
                rs.getInt("codigo_tentativas"),
                confirmado == null ? null : confirmado.toInstant());
    }
}
