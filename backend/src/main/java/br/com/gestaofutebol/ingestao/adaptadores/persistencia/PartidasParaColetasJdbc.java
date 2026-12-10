package br.com.gestaofutebol.ingestao.adaptadores.persistencia;

import br.com.gestaofutebol.ingestao.dominio.PartidaParaColeta;
import br.com.gestaofutebol.ingestao.dominio.PartidasParaColetas;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Leitura direta das partidas do calendário (só o que a ingestão precisa, numa consulta). */
@Repository
class PartidasParaColetasJdbc implements PartidasParaColetas {

    /** Só o time do clube joga contra o adversário: a partida de outro confronto não tem adversário. */
    private static final String SELECT = "SELECT p.id, p.data_hora, (p.mandante_id = c.time_id) AS mandante,"
            + " CASE WHEN p.mandante_id = c.time_id THEN p.visitante_id ELSE p.mandante_id END AS adversario_id,"
            + " t.nome AS adversario_nome, p.situacao"
            + " FROM partida p JOIN clube c ON c.id = p.clube_id"
            + " JOIN time_futebol t ON t.id = CASE WHEN p.mandante_id = c.time_id THEN p.visitante_id"
            + " ELSE p.mandante_id END";

    private final NamedParameterJdbcTemplate jdbc;

    PartidasParaColetasJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<PartidaParaColeta> comInicioEntre(UUID clubeId, Instant de, Instant ate) {
        return jdbc.query(
                SELECT + " WHERE p.clube_id = :clube AND c.time_id IN (p.mandante_id, p.visitante_id)"
                        + " AND p.data_hora > :de AND p.data_hora <= :ate ORDER BY p.data_hora",
                new MapSqlParameterSource()
                        .addValue("clube", clubeId)
                        .addValue("de", Timestamp.from(de))
                        .addValue("ate", Timestamp.from(ate)),
                PartidasParaColetasJdbc::mapear);
    }

    @Override
    public Optional<PartidaParaColeta> porId(UUID clubeId, UUID partidaId) {
        return jdbc
                .query(
                        SELECT + " WHERE p.clube_id = :clube AND p.id = :id",
                        new MapSqlParameterSource().addValue("clube", clubeId).addValue("id", partidaId),
                        PartidasParaColetasJdbc::mapear)
                .stream()
                .findFirst();
    }

    private static PartidaParaColeta mapear(ResultSet rs, int i) throws SQLException {
        return new PartidaParaColeta(
                rs.getObject("id", UUID.class),
                rs.getTimestamp("data_hora").toInstant(),
                rs.getObject("adversario_id", UUID.class),
                rs.getString("adversario_nome"),
                rs.getBoolean("mandante"),
                "AGENDADA".equals(rs.getString("situacao")),
                "ADIADA".equals(rs.getString("situacao")));
    }
}
