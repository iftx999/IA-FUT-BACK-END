package br.com.gestaofutebol.carga.adaptadores.persistencia;

import br.com.gestaofutebol.carga.dominio.CargaTreino;
import br.com.gestaofutebol.carga.dominio.CargasDeTreino;
import br.com.gestaofutebol.carga.dominio.OrigemDaCarga;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;

@Repository
class CargasDeTreinoJdbc implements CargasDeTreino {

    private static final String COLUNAS = "id, clube_id, atleta_id, data, sessao, minutos, carga, pse, origem";
    private static final String UPSERT = "INSERT INTO carga_treino (" + COLUNAS + ") VALUES (:id, :clube, :atleta,"
            + " :data, :sessao, :minutos, :carga, :pse, :origem)"
            + " ON CONFLICT (clube_id, atleta_id, data, sessao) DO UPDATE SET minutos = EXCLUDED.minutos,"
            + " carga = EXCLUDED.carga, pse = EXCLUDED.pse, origem = EXCLUDED.origem, atualizado_em = now()";

    private final NamedParameterJdbcTemplate jdbc;

    CargasDeTreinoJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public CargaTreino salvar(CargaTreino carga) {
        jdbc.update(UPSERT, parametros(carga));
        return jdbc.queryForObject(
                "SELECT " + COLUNAS + " FROM carga_treino WHERE clube_id = :clube AND atleta_id = :atleta"
                        + " AND data = :data AND sessao = :sessao",
                parametros(carga),
                (rs, i) -> mapear(rs));
    }

    @Override
    public void salvarTodas(Collection<CargaTreino> cargas) {
        if (!cargas.isEmpty()) {
            jdbc.batchUpdate(
                    UPSERT, cargas.stream().map(CargasDeTreinoJdbc::parametros).toArray(SqlParameterSource[]::new));
        }
    }

    @Override
    public Optional<CargaTreino> porId(UUID clubeId, UUID id) {
        return jdbc
                .query(
                        "SELECT " + COLUNAS + " FROM carga_treino WHERE clube_id = :clube AND id = :id",
                        Map.of("clube", clubeId, "id", id),
                        (rs, i) -> mapear(rs))
                .stream()
                .findFirst();
    }

    @Override
    public void remover(UUID clubeId, UUID id) {
        jdbc.update(
                "DELETE FROM carga_treino WHERE clube_id = :clube AND id = :id", Map.of("clube", clubeId, "id", id));
    }

    @Override
    public List<CargaTreino> doPeriodo(UUID clubeId, UUID atletaId, LocalDate de, LocalDate ate) {
        var p = new MapSqlParameterSource()
                .addValue("clube", clubeId)
                .addValue("atleta", atletaId)
                .addValue("de", Date.valueOf(de))
                .addValue("ate", Date.valueOf(ate));
        return jdbc.query(
                "SELECT " + COLUNAS + " FROM carga_treino WHERE clube_id = :clube AND data BETWEEN :de AND :ate"
                        + (atletaId == null ? "" : " AND atleta_id = :atleta")
                        + " ORDER BY data DESC, sessao DESC",
                p,
                (rs, i) -> mapear(rs));
    }

    private static MapSqlParameterSource parametros(CargaTreino c) {
        return new MapSqlParameterSource()
                .addValue("id", c.id())
                .addValue("clube", c.clubeId())
                .addValue("atleta", c.atletaId())
                .addValue("data", Date.valueOf(c.data()))
                .addValue("sessao", c.sessao())
                .addValue("minutos", c.minutos())
                .addValue("carga", c.carga())
                .addValue("pse", c.pse())
                .addValue("origem", c.origem().name());
    }

    private static CargaTreino mapear(ResultSet rs) throws SQLException {
        return new CargaTreino(
                rs.getObject("id", UUID.class),
                rs.getObject("clube_id", UUID.class),
                rs.getObject("atleta_id", UUID.class),
                rs.getDate("data").toLocalDate(),
                rs.getInt("sessao"),
                rs.getInt("minutos"),
                rs.getBigDecimal("carga"),
                rs.getObject("pse", Integer.class),
                OrigemDaCarga.valueOf(rs.getString("origem")));
    }
}
