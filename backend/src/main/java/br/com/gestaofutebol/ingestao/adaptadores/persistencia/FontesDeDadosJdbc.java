package br.com.gestaofutebol.ingestao.adaptadores.persistencia;

import br.com.gestaofutebol.ingestao.dominio.FonteDados;
import br.com.gestaofutebol.ingestao.dominio.FontesDeDados;
import br.com.gestaofutebol.ingestao.dominio.ModoDeUso;
import br.com.gestaofutebol.ingestao.dominio.TipoDeFonte;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class FontesDeDadosJdbc implements FontesDeDados {

    private static final String COLUNAS =
            "id, clube_id, nome, tipo, url, conector, peso_confianca, modo_uso, ativa, antecedencias_min";

    private final NamedParameterJdbcTemplate jdbc;

    FontesDeDadosJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<FonteDados> doClube(UUID clubeId) {
        return jdbc.query(
                "SELECT " + COLUNAS + " FROM fonte_dados WHERE clube_id = :clube ORDER BY nome",
                Map.of("clube", clubeId),
                (rs, i) -> mapear(rs));
    }

    @Override
    public List<FonteDados> ativas(UUID clubeId) {
        return jdbc.query(
                "SELECT " + COLUNAS + " FROM fonte_dados WHERE clube_id = :clube AND ativa ORDER BY nome",
                Map.of("clube", clubeId),
                (rs, i) -> mapear(rs));
    }

    @Override
    public Optional<FonteDados> porId(UUID clubeId, UUID id) {
        return jdbc
                .query(
                        "SELECT " + COLUNAS + " FROM fonte_dados WHERE clube_id = :clube AND id = :id",
                        Map.of("clube", clubeId, "id", id),
                        (rs, i) -> mapear(rs))
                .stream()
                .findFirst();
    }

    @Override
    public FonteDados salvar(FonteDados f) {
        jdbc.update(
                "INSERT INTO fonte_dados (" + COLUNAS + ") VALUES (:id, :clube, :nome, :tipo, :url, :conector, :peso,"
                        + " :modo, :ativa, CAST(:antecedencias AS INTEGER[]))"
                        + " ON CONFLICT (id) DO UPDATE SET nome = EXCLUDED.nome, tipo = EXCLUDED.tipo,"
                        + " url = EXCLUDED.url, conector = EXCLUDED.conector, peso_confianca = EXCLUDED.peso_confianca,"
                        + " modo_uso = EXCLUDED.modo_uso, ativa = EXCLUDED.ativa,"
                        + " antecedencias_min = EXCLUDED.antecedencias_min, atualizado_em = now()"
                        + " WHERE fonte_dados.clube_id = EXCLUDED.clube_id",
                new MapSqlParameterSource()
                        .addValue("id", f.id())
                        .addValue("clube", f.clubeId())
                        .addValue("nome", f.nome())
                        .addValue("tipo", f.tipo().name())
                        .addValue("url", f.url())
                        .addValue("conector", f.conector())
                        .addValue("peso", f.pesoDeConfianca())
                        .addValue("modo", f.modoDeUso().name())
                        .addValue("ativa", f.ativa())
                        .addValue("antecedencias", literal(f.antecedencias())));
        return f;
    }

    @Override
    public void registrarInclusao(UUID clubeId, UUID fonteId, UUID usuarioId, Instant em) {
        jdbc.update(
                "UPDATE fonte_dados SET adicionada_por = :usuario, direito_confirmado_em = :em"
                        + " WHERE clube_id = :clube AND id = :id",
                new MapSqlParameterSource()
                        .addValue("usuario", usuarioId)
                        .addValue("em", Timestamp.from(em))
                        .addValue("clube", clubeId)
                        .addValue("id", fonteId));
    }

    @Override
    public Map<UUID, Inclusao> inclusoes(UUID clubeId) {
        Map<UUID, Inclusao> porFonte = new HashMap<>();
        jdbc.query(
                "SELECT f.id, f.adicionada_por, u.nome, f.direito_confirmado_em FROM fonte_dados f"
                        + " JOIN usuario u ON u.id = f.adicionada_por"
                        + " WHERE f.clube_id = :clube AND f.adicionada_por IS NOT NULL",
                Map.of("clube", clubeId),
                rs -> {
                    Timestamp em = rs.getTimestamp("direito_confirmado_em");
                    porFonte.put(
                            rs.getObject("id", UUID.class),
                            new Inclusao(
                                    rs.getObject("adicionada_por", UUID.class),
                                    rs.getString("nome"),
                                    em == null ? null : em.toInstant()));
                });
        return porFonte;
    }

    private static String literal(List<Duration> antecedencias) {
        return antecedencias.stream().map(d -> Long.toString(d.toMinutes())).collect(Collectors.joining(",", "{", "}"));
    }

    private static FonteDados mapear(ResultSet rs) throws SQLException {
        Array array = rs.getArray("antecedencias_min");
        Integer[] minutos = (Integer[]) array.getArray();
        return new FonteDados(
                rs.getObject("id", UUID.class),
                rs.getObject("clube_id", UUID.class),
                rs.getString("nome"),
                TipoDeFonte.valueOf(rs.getString("tipo")),
                rs.getString("url"),
                rs.getString("conector"),
                rs.getBigDecimal("peso_confianca"),
                ModoDeUso.valueOf(rs.getString("modo_uso")),
                rs.getBoolean("ativa"),
                Arrays.stream(minutos).map(Duration::ofMinutes).toList());
    }
}
