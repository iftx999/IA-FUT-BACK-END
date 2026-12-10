package br.com.gestaofutebol.fadiga.adaptadores.persistencia;

import br.com.gestaofutebol.fadiga.dominio.EstadosDeFadiga;
import br.com.gestaofutebol.fadiga.dominio.NivelDeFadiga;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class EstadosDeFadigaJdbc implements EstadosDeFadiga {

    private final NamedParameterJdbcTemplate jdbc;

    EstadosDeFadigaJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Map<UUID, NivelDeFadiga> doClube(UUID clubeId) {
        Map<UUID, NivelDeFadiga> niveis = new HashMap<>();
        jdbc.query(
                "SELECT atleta_id, nivel FROM fadiga_atleta WHERE clube_id = :clube", Map.of("clube", clubeId), rs -> {
                    niveis.put(rs.getObject("atleta_id", UUID.class), NivelDeFadiga.valueOf(rs.getString("nivel")));
                });
        return niveis;
    }

    @Override
    public void salvar(UUID clubeId, UUID atletaId, NivelDeFadiga nivel, Instant desde) {
        jdbc.update(
                "INSERT INTO fadiga_atleta (atleta_id, clube_id, nivel, desde) VALUES (:atleta, :clube, :nivel,"
                        + " :desde) ON CONFLICT (atleta_id) DO UPDATE SET nivel = EXCLUDED.nivel, desde ="
                        + " EXCLUDED.desde",
                new MapSqlParameterSource()
                        .addValue("atleta", atletaId)
                        .addValue("clube", clubeId)
                        .addValue("nivel", nivel.name())
                        .addValue("desde", Timestamp.from(desde)));
    }

    @Override
    public void travar(UUID clubeId) {
        jdbc.query(
                "SELECT pg_advisory_xact_lock(hashtextextended('fadiga:' || :clube, 0))",
                Map.of("clube", clubeId.toString()),
                rs -> {});
    }

    @Override
    public List<UUID> clubesComAtletas() {
        return jdbc.getJdbcTemplate().queryForList("SELECT * FROM fadiga_clubes_com_atletas()", UUID.class);
    }
}
