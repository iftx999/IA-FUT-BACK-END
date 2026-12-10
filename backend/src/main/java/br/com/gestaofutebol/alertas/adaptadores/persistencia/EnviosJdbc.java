package br.com.gestaofutebol.alertas.adaptadores.persistencia;

import br.com.gestaofutebol.alertas.dominio.whatsapp.Envio;
import br.com.gestaofutebol.alertas.dominio.whatsapp.Envios;
import br.com.gestaofutebol.alertas.dominio.whatsapp.SituacaoDoEnvio;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class EnviosJdbc implements Envios {

    private final NamedParameterJdbcTemplate jdbc;

    EnviosJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void criar(Envio e) {
        jdbc.update(
                "INSERT INTO whatsapp_envio (id, clube_id, usuario_id, notificacao_id, modelo, situacao, enviar_em,"
                        + " tentativas, motivo, id_no_provedor, atualizado_em) VALUES (:id, :clube, :usuario,"
                        + " :notificacao, :modelo, :situacao, :enviar, :tentativas, :motivo, :externo, :atualizado)",
                parametros(e));
    }

    @Override
    public void atualizar(Envio e) {
        jdbc.update(
                "UPDATE whatsapp_envio SET situacao = :situacao, enviar_em = :enviar, tentativas = :tentativas,"
                        + " motivo = :motivo, id_no_provedor = :externo, atualizado_em = :atualizado"
                        + " WHERE id = :id AND clube_id = :clube",
                parametros(e));
    }

    @Override
    public Optional<Envio> proximoDevido(UUID clubeId, Instant agora) {
        return jdbc
                .query(
                        "SELECT * FROM whatsapp_envio WHERE clube_id = :clube AND situacao = 'PENDENTE'"
                                + " AND enviar_em <= :agora ORDER BY enviar_em, id LIMIT 1 FOR UPDATE SKIP LOCKED",
                        new MapSqlParameterSource("clube", clubeId).addValue("agora", Timestamp.from(agora)),
                        (rs, i) -> ler(rs))
                .stream()
                .findFirst();
    }

    @Override
    public Optional<Envio> porIdNoProvedor(UUID clubeId, String idNoProvedor) {
        return jdbc
                .query(
                        "SELECT * FROM whatsapp_envio WHERE clube_id = :clube AND id_no_provedor = :externo FOR UPDATE",
                        new MapSqlParameterSource("clube", clubeId).addValue("externo", idNoProvedor),
                        (rs, i) -> ler(rs))
                .stream()
                .findFirst();
    }

    @Override
    public Optional<UUID> clubeDoEnvio(String idNoProvedor) {
        return jdbc
                .queryForList(
                        "SELECT * FROM whatsapp_clube_do_envio(:externo)",
                        new MapSqlParameterSource("externo", idNoProvedor),
                        UUID.class)
                .stream()
                .findFirst();
    }

    @Override
    public List<UUID> clubesComDevidos(Instant agora) {
        return jdbc.queryForList(
                "SELECT * FROM whatsapp_clubes_com_envio_devido(:agora)",
                new MapSqlParameterSource("agora", Timestamp.from(agora)),
                UUID.class);
    }

    @Override
    public OptionalInt reservar(UUID clubeId, LocalDate dia, int limite) {
        return jdbc
                .queryForList(
                        "INSERT INTO whatsapp_uso_diario AS u (clube_id, dia, mensagens) VALUES (:clube, :dia, 1)"
                                + " ON CONFLICT (clube_id, dia) DO UPDATE SET mensagens = u.mensagens + 1"
                                + " WHERE u.mensagens < :limite RETURNING u.mensagens",
                        uso(clubeId, dia).addValue("limite", limite),
                        Integer.class)
                .stream()
                .mapToInt(Integer::intValue)
                .findFirst();
    }

    @Override
    public void devolver(UUID clubeId, LocalDate dia) {
        jdbc.update(
                "UPDATE whatsapp_uso_diario SET mensagens = mensagens - 1"
                        + " WHERE clube_id = :clube AND dia = :dia AND mensagens > 0",
                uso(clubeId, dia));
    }

    @Override
    public int usadas(UUID clubeId, LocalDate dia) {
        return jdbc
                .queryForList(
                        "SELECT mensagens FROM whatsapp_uso_diario WHERE clube_id = :clube AND dia = :dia",
                        uso(clubeId, dia),
                        Integer.class)
                .stream()
                .findFirst()
                .orElse(0);
    }

    @Override
    public Map<SituacaoDoEnvio, Integer> porSituacao(UUID clubeId, Instant de, Instant ate) {
        Map<SituacaoDoEnvio, Integer> total = new EnumMap<>(SituacaoDoEnvio.class);
        jdbc.query(
                "SELECT situacao, count(*) AS total FROM whatsapp_envio WHERE clube_id = :clube"
                        + " AND atualizado_em >= :de AND atualizado_em < :ate GROUP BY situacao",
                new MapSqlParameterSource("clube", clubeId)
                        .addValue("de", Timestamp.from(de))
                        .addValue("ate", Timestamp.from(ate)),
                rs -> {
                    total.put(SituacaoDoEnvio.valueOf(rs.getString("situacao")), rs.getInt("total"));
                });
        return total;
    }

    private static MapSqlParameterSource uso(UUID clubeId, LocalDate dia) {
        return new MapSqlParameterSource("clube", clubeId).addValue("dia", dia);
    }

    private static MapSqlParameterSource parametros(Envio e) {
        return new MapSqlParameterSource("id", e.id())
                .addValue("clube", e.clubeId())
                .addValue("usuario", e.usuarioId())
                .addValue("notificacao", e.notificacaoId())
                .addValue("modelo", e.modelo())
                .addValue("situacao", e.situacao().name())
                .addValue("enviar", Timestamp.from(e.enviarEm()))
                .addValue("tentativas", e.tentativas())
                .addValue("motivo", e.motivo())
                .addValue("externo", e.idNoProvedor())
                .addValue("atualizado", Timestamp.from(e.atualizadoEm()));
    }

    private static Envio ler(ResultSet rs) throws SQLException {
        return new Envio(
                rs.getObject("id", UUID.class),
                rs.getObject("clube_id", UUID.class),
                rs.getObject("usuario_id", UUID.class),
                rs.getObject("notificacao_id", UUID.class),
                rs.getString("modelo"),
                SituacaoDoEnvio.valueOf(rs.getString("situacao")),
                rs.getTimestamp("enviar_em").toInstant(),
                rs.getInt("tentativas"),
                rs.getString("motivo"),
                rs.getString("id_no_provedor"),
                rs.getTimestamp("atualizado_em").toInstant());
    }
}
