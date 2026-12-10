package br.com.gestaofutebol.compartilhado.adaptadores.persistencia;

import br.com.gestaofutebol.compartilhado.aplicacao.SaidaDeEventos;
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

@Repository
class SaidaDeEventosJdbc implements SaidaDeEventos {

    private static final String COLUNAS = "id, clube_id, nome, conteudo";

    private final NamedParameterJdbcTemplate jdbc;

    SaidaDeEventosJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void gravar(EventoGravado evento, Instant agora) {
        jdbc.update(
                "INSERT INTO evento_saida (id, clube_id, nome, conteudo, criado_em) VALUES (:id, :clube, :nome,"
                        + " :conteudo, :agora)",
                new MapSqlParameterSource()
                        .addValue("id", evento.id())
                        .addValue("clube", evento.clubeId())
                        .addValue("nome", evento.nome())
                        .addValue("conteudo", evento.conteudo())
                        .addValue("agora", Timestamp.from(agora)));
    }

    @Override
    public Optional<EventoGravado> pendente(UUID clubeId, UUID id) {
        return jdbc
                .query(
                        "SELECT " + COLUNAS + " FROM evento_saida WHERE clube_id = :clube AND id = :id"
                                + " AND publicado_em IS NULL",
                        new MapSqlParameterSource().addValue("clube", clubeId).addValue("id", id),
                        (rs, i) -> mapear(rs))
                .stream()
                .findFirst();
    }

    @Override
    public List<EventoGravado> pendentes(UUID clubeId, Instant antesDe) {
        return jdbc.query(
                "SELECT " + COLUNAS + " FROM evento_saida WHERE clube_id = :clube AND publicado_em IS NULL"
                        + " AND criado_em < :antes ORDER BY criado_em LIMIT 500",
                new MapSqlParameterSource().addValue("clube", clubeId).addValue("antes", Timestamp.from(antesDe)),
                (rs, i) -> mapear(rs));
    }

    @Override
    public void marcarPublicado(UUID id, Instant agora) {
        jdbc.update(
                "UPDATE evento_saida SET publicado_em = :agora WHERE id = :id AND publicado_em IS NULL",
                new MapSqlParameterSource().addValue("id", id).addValue("agora", Timestamp.from(agora)));
    }

    @Override
    public List<UUID> clubesComPendentes(Instant antesDe) {
        return jdbc.queryForList(
                "SELECT * FROM eventos_clubes_com_saida_pendente(:antes)",
                new MapSqlParameterSource("antes", Timestamp.from(antesDe)),
                UUID.class);
    }

    private static EventoGravado mapear(ResultSet rs) throws SQLException {
        return new EventoGravado(
                rs.getObject("id", UUID.class),
                rs.getObject("clube_id", UUID.class),
                rs.getString("nome"),
                rs.getString("conteudo"));
    }
}
