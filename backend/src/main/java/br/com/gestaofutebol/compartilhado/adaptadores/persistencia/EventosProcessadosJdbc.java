package br.com.gestaofutebol.compartilhado.adaptadores.persistencia;

import br.com.gestaofutebol.compartilhado.aplicacao.EventosProcessados;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class EventosProcessadosJdbc implements EventosProcessados {

    private final NamedParameterJdbcTemplate jdbc;

    EventosProcessadosJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean registrar(String consumidor, UUID eventoId, UUID clubeId) {
        return jdbc.update(
                        "INSERT INTO evento_processado (consumidor, evento_id, clube_id) VALUES (:consumidor, :evento,"
                                + " :clube) ON CONFLICT DO NOTHING",
                        new MapSqlParameterSource()
                                .addValue("consumidor", consumidor)
                                .addValue("evento", eventoId)
                                .addValue("clube", clubeId))
                == 1;
    }

    @Override
    public boolean processado(String consumidor, UUID eventoId) {
        Boolean existe = jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM evento_processado WHERE consumidor = :consumidor AND evento_id = :evento)",
                new MapSqlParameterSource().addValue("consumidor", consumidor).addValue("evento", eventoId),
                Boolean.class);
        return Boolean.TRUE.equals(existe);
    }
}
