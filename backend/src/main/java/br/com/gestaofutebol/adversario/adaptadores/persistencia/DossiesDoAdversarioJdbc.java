package br.com.gestaofutebol.adversario.adaptadores.persistencia;

import br.com.gestaofutebol.adversario.dominio.DossieDoAdversario;
import br.com.gestaofutebol.adversario.dominio.DossieGerado;
import br.com.gestaofutebol.adversario.dominio.DossiesDoAdversario;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

@Repository
class DossiesDoAdversarioJdbc implements DossiesDoAdversario {

    private static final String SELECT =
            "SELECT id, versao, gerado_em, gerado_por, conteudo::text AS conteudo FROM dossie_adversario";

    private final NamedParameterJdbcTemplate jdbc;
    private final JsonMapper json;
    private final Clock relogio;

    DossiesDoAdversarioJdbc(NamedParameterJdbcTemplate jdbc, JsonMapper json, Clock relogio) {
        this.jdbc = jdbc;
        this.json = json;
        this.relogio = relogio;
    }

    @Override
    public DossieGerado gravar(UUID clubeId, DossieDoAdversario dossie, UUID geradoPor) {
        UUID id = UUID.randomUUID();
        Instant agora = Instant.now(relogio).truncatedTo(ChronoUnit.MICROS);
        // A trava da partida serializa gerações simultâneas; a unicidade da versão é a garantia final.
        jdbc.query(
                "SELECT id FROM partida WHERE id = :partida AND clube_id = :clube FOR UPDATE",
                new MapSqlParameterSource()
                        .addValue("partida", dossie.partidaId())
                        .addValue("clube", clubeId),
                rs -> {});
        Integer versao = jdbc.queryForObject(
                "SELECT coalesce(max(versao), 0) + 1 FROM dossie_adversario WHERE clube_id = :clube AND partida_id = :partida",
                new MapSqlParameterSource().addValue("clube", clubeId).addValue("partida", dossie.partidaId()),
                Integer.class);
        jdbc.update(
                "INSERT INTO dossie_adversario (id, clube_id, partida_id, adversario_id, versao, formato, conteudo,"
                        + " gerado_em, gerado_por) VALUES (:id, :clube, :partida, :adversario, :versao, :formato,"
                        + " CAST(:conteudo AS jsonb), :em, :por)",
                new MapSqlParameterSource()
                        .addValue("id", id)
                        .addValue("clube", clubeId)
                        .addValue("partida", dossie.partidaId())
                        .addValue("adversario", dossie.adversarioId())
                        .addValue("versao", versao)
                        .addValue("formato", dossie.formato())
                        .addValue("conteudo", json.writeValueAsString(dossie))
                        .addValue("em", Timestamp.from(agora))
                        .addValue("por", geradoPor));
        return new DossieGerado(id, versao, agora, geradoPor, dossie);
    }

    @Override
    public Optional<DossieGerado> porId(UUID clubeId, UUID id) {
        return jdbc
                .query(
                        SELECT + " WHERE clube_id = :clube AND id = :id",
                        new MapSqlParameterSource().addValue("clube", clubeId).addValue("id", id),
                        this::dossie)
                .stream()
                .findFirst();
    }

    @Override
    public Pagina<DossieGerado> daPartida(UUID clubeId, UUID partidaId, PedidoPagina pedido) {
        var p = new MapSqlParameterSource()
                .addValue("clube", clubeId)
                .addValue("partida", partidaId)
                .addValue("limite", pedido.tamanho())
                .addValue("inicio", (long) pedido.pagina() * pedido.tamanho());
        String onde = " WHERE clube_id = :clube AND partida_id = :partida";
        Long total = jdbc.queryForObject("SELECT count(*) FROM dossie_adversario" + onde, p, Long.class);
        List<DossieGerado> itens =
                jdbc.query(SELECT + onde + " ORDER BY versao DESC LIMIT :limite OFFSET :inicio", p, this::dossie);
        return new Pagina<>(itens, pedido.pagina(), pedido.tamanho(), total == null ? 0 : total);
    }

    private DossieGerado dossie(ResultSet rs, int i) throws SQLException {
        return new DossieGerado(
                rs.getObject("id", UUID.class),
                rs.getInt("versao"),
                rs.getTimestamp("gerado_em").toInstant(),
                rs.getObject("gerado_por", UUID.class),
                json.readValue(rs.getString("conteudo"), DossieDoAdversario.class));
    }
}
