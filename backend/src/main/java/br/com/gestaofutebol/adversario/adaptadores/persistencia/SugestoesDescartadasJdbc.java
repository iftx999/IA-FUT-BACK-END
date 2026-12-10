package br.com.gestaofutebol.adversario.adaptadores.persistencia;

import br.com.gestaofutebol.adversario.dominio.MotivoDoDescarte;
import br.com.gestaofutebol.adversario.dominio.SugestaoDescartada;
import br.com.gestaofutebol.adversario.dominio.SugestoesDescartadas;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class SugestoesDescartadasJdbc implements SugestoesDescartadas {

    private final NamedParameterJdbcTemplate jdbc;

    SugestoesDescartadasJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<SugestaoDescartada> daPartida(UUID clubeId, UUID partidaId) {
        return jdbc.query(
                "SELECT id, partida_id, relatorio_id, afirmacao, chave, motivo, descartada_por, descartada_em"
                        + " FROM sugestao_descartada WHERE clube_id = :clube AND partida_id = :partida"
                        + " AND restaurada_em IS NULL ORDER BY descartada_em, id",
                new MapSqlParameterSource().addValue("clube", clubeId).addValue("partida", partidaId),
                (rs, i) -> new SugestaoDescartada(
                        rs.getObject("id", UUID.class),
                        rs.getObject("partida_id", UUID.class),
                        rs.getObject("relatorio_id", UUID.class),
                        rs.getInt("afirmacao"),
                        rs.getString("chave"),
                        MotivoDoDescarte.valueOf(rs.getString("motivo")),
                        rs.getObject("descartada_por", UUID.class),
                        rs.getTimestamp("descartada_em").toInstant()));
    }

    @Override
    public void descartar(UUID clubeId, SugestaoDescartada s) {
        jdbc.update(
                "INSERT INTO sugestao_descartada (id, clube_id, partida_id, relatorio_id, afirmacao, chave, motivo,"
                        + " descartada_por, descartada_em) VALUES (:id, :clube, :partida, :relatorio, :afirmacao,"
                        + " :chave, :motivo, :por, :em)"
                        + " ON CONFLICT (clube_id, partida_id, chave) WHERE restaurada_em IS NULL DO NOTHING",
                new MapSqlParameterSource()
                        .addValue("id", s.id())
                        .addValue("clube", clubeId)
                        .addValue("partida", s.partidaId())
                        .addValue("relatorio", s.relatorioId())
                        .addValue("afirmacao", s.afirmacao())
                        .addValue("chave", s.chave())
                        .addValue("motivo", s.motivo().name())
                        .addValue("por", s.descartadaPor())
                        .addValue("em", Timestamp.from(s.descartadaEm())));
    }

    @Override
    public void restaurar(UUID clubeId, UUID partidaId, String chave, UUID por, Instant em) {
        jdbc.update(
                "UPDATE sugestao_descartada SET restaurada_por = :por, restaurada_em = :em"
                        + " WHERE clube_id = :clube AND partida_id = :partida AND chave = :chave"
                        + " AND restaurada_em IS NULL",
                new MapSqlParameterSource()
                        .addValue("clube", clubeId)
                        .addValue("partida", partidaId)
                        .addValue("chave", chave)
                        .addValue("por", por)
                        .addValue("em", Timestamp.from(em)));
    }
}
