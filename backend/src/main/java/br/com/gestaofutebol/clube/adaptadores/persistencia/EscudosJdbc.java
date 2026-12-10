package br.com.gestaofutebol.clube.adaptadores.persistencia;

import br.com.gestaofutebol.clube.dominio.Escudo;
import br.com.gestaofutebol.clube.dominio.Escudos;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class EscudosJdbc implements Escudos {

    private final NamedParameterJdbcTemplate jdbc;

    EscudosJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Escudo> doClube(UUID clubeId) {
        return jdbc
                .query(
                        "SELECT conteudo, tipo, atualizado_em FROM clube_escudo WHERE clube_id = :clube",
                        Map.of("clube", clubeId),
                        (rs, i) -> new Escudo(
                                clubeId,
                                rs.getBytes("conteudo"),
                                Escudo.TipoDeImagem.valueOf(rs.getString("tipo")),
                                rs.getTimestamp("atualizado_em").toInstant()))
                .stream()
                .findFirst();
    }

    @Override
    public Optional<Instant> atualizadoEm(UUID clubeId) {
        return jdbc
                .queryForList(
                        "SELECT atualizado_em FROM clube_escudo WHERE clube_id = :clube",
                        Map.of("clube", clubeId),
                        Timestamp.class)
                .stream()
                .findFirst()
                .map(Timestamp::toInstant);
    }

    @Override
    public void salvar(Escudo escudo) {
        jdbc.update(
                "INSERT INTO clube_escudo (clube_id, conteudo, tipo, atualizado_em) VALUES (:clube, :conteudo, :tipo, :quando)"
                        + " ON CONFLICT (clube_id) DO UPDATE SET conteudo = EXCLUDED.conteudo, tipo = EXCLUDED.tipo,"
                        + " atualizado_em = EXCLUDED.atualizado_em",
                new MapSqlParameterSource()
                        .addValue("clube", escudo.clubeId())
                        .addValue("conteudo", escudo.conteudo())
                        .addValue("tipo", escudo.tipo().name())
                        .addValue("quando", Timestamp.from(escudo.atualizadoEm())));
    }

    @Override
    public void remover(UUID clubeId) {
        jdbc.update("DELETE FROM clube_escudo WHERE clube_id = :clube", Map.of("clube", clubeId));
    }
}
