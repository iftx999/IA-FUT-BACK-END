package br.com.gestaofutebol.adversario.adaptadores.persistencia;

import br.com.gestaofutebol.adversario.dominio.RelatorioDoAdversario;
import br.com.gestaofutebol.adversario.dominio.RelatorioGerado;
import br.com.gestaofutebol.adversario.dominio.RelatoriosDoAdversario;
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
import java.util.stream.Collectors;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

@Repository
class RelatoriosDoAdversarioJdbc implements RelatoriosDoAdversario {

    private static final String SELECT =
            "SELECT id, versao, gerado_em, gerado_por, conteudo::text AS conteudo FROM relatorio_adversario";

    private final NamedParameterJdbcTemplate jdbc;
    private final JsonMapper json;
    private final Clock relogio;

    RelatoriosDoAdversarioJdbc(NamedParameterJdbcTemplate jdbc, JsonMapper json, Clock relogio) {
        this.jdbc = jdbc;
        this.json = json;
        this.relogio = relogio;
    }

    @Override
    public RelatorioGerado gravar(UUID clubeId, RelatorioDoAdversario relatorio, UUID geradoPor) {
        UUID id = UUID.randomUUID();
        Instant agora = Instant.now(relogio).truncatedTo(ChronoUnit.MICROS);
        // A trava da partida serializa publicações simultâneas; a unicidade da versão é a garantia final.
        jdbc.query(
                "SELECT id FROM partida WHERE id = :partida AND clube_id = :clube FOR UPDATE",
                new MapSqlParameterSource()
                        .addValue("partida", relatorio.partidaId())
                        .addValue("clube", clubeId),
                rs -> {});
        Integer versao = jdbc.queryForObject(
                "SELECT coalesce(max(versao), 0) + 1 FROM relatorio_adversario WHERE clube_id = :clube AND partida_id = :partida",
                new MapSqlParameterSource().addValue("clube", clubeId).addValue("partida", relatorio.partidaId()),
                Integer.class);
        jdbc.update(
                "INSERT INTO relatorio_adversario (id, clube_id, partida_id, dossie_id, versao, formato, conteudo,"
                        + " fatos_citados, modelo, versao_prompt, gerado_em, gerado_por) VALUES (:id, :clube, :partida,"
                        + " :dossie, :versao, :formato, CAST(:conteudo AS jsonb), CAST(:fatos AS uuid[]), :modelo,"
                        + " :versaoPrompt, :em, :por)",
                new MapSqlParameterSource()
                        .addValue("id", id)
                        .addValue("clube", clubeId)
                        .addValue("partida", relatorio.partidaId())
                        .addValue("dossie", relatorio.dossieId())
                        .addValue(
                                "fatos",
                                relatorio.fatosCitados().stream()
                                        .map(UUID::toString)
                                        .collect(Collectors.joining(",", "{", "}")))
                        .addValue("modelo", relatorio.modelo())
                        .addValue("versaoPrompt", relatorio.versaoPrompt())
                        .addValue("versao", versao)
                        .addValue("formato", relatorio.formato())
                        .addValue("conteudo", json.writeValueAsString(relatorio))
                        .addValue("em", Timestamp.from(agora))
                        .addValue("por", geradoPor));
        return new RelatorioGerado(id, versao, agora, geradoPor, relatorio);
    }

    @Override
    public Optional<RelatorioGerado> porId(UUID clubeId, UUID id) {
        return jdbc
                .query(
                        SELECT + " WHERE clube_id = :clube AND id = :id",
                        new MapSqlParameterSource().addValue("clube", clubeId).addValue("id", id),
                        this::relatorio)
                .stream()
                .findFirst();
    }

    @Override
    public Optional<RelatorioGerado> anterior(UUID clubeId, UUID partidaId, int versao) {
        return jdbc
                .query(
                        SELECT + " WHERE clube_id = :clube AND partida_id = :partida AND versao < :versao"
                                + " ORDER BY versao DESC LIMIT 1",
                        new MapSqlParameterSource()
                                .addValue("clube", clubeId)
                                .addValue("partida", partidaId)
                                .addValue("versao", versao),
                        this::relatorio)
                .stream()
                .findFirst();
    }

    @Override
    public Pagina<RelatorioGerado> daPartida(UUID clubeId, UUID partidaId, PedidoPagina pedido) {
        var p = new MapSqlParameterSource()
                .addValue("clube", clubeId)
                .addValue("partida", partidaId)
                .addValue("limite", pedido.tamanho())
                .addValue("inicio", (long) pedido.pagina() * pedido.tamanho());
        String onde = " WHERE clube_id = :clube AND partida_id = :partida";
        Long total = jdbc.queryForObject("SELECT count(*) FROM relatorio_adversario" + onde, p, Long.class);
        List<RelatorioGerado> itens =
                jdbc.query(SELECT + onde + " ORDER BY versao DESC LIMIT :limite OFFSET :inicio", p, this::relatorio);
        return new Pagina<>(itens, pedido.pagina(), pedido.tamanho(), total == null ? 0 : total);
    }

    private RelatorioGerado relatorio(ResultSet rs, int i) throws SQLException {
        return new RelatorioGerado(
                rs.getObject("id", UUID.class),
                rs.getInt("versao"),
                rs.getTimestamp("gerado_em").toInstant(),
                rs.getObject("gerado_por", UUID.class),
                json.readValue(rs.getString("conteudo"), RelatorioDoAdversario.class));
    }
}
