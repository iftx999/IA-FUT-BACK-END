package br.com.gestaofutebol.calendario.adaptadores.persistencia;

import br.com.gestaofutebol.calendario.dominio.ConferenciaDaTabela;
import br.com.gestaofutebol.calendario.dominio.DivergenciaDeTabela;
import br.com.gestaofutebol.calendario.dominio.DivergenciasDeTabela;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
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
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Repository
class DivergenciasDeTabelaJdbc implements DivergenciasDeTabela {

    private static final TypeReference<List<ConferenciaDaTabela.Diferenca>> DIFERENCAS = new TypeReference<>() {};
    private static final String COLUNAS = "id, clube_id, competicao_id, fonte_id, fonte, coleta_id, chave,"
            + " diferencas::text AS diferencas, situacao, detectada_em, superada_em";

    private final NamedParameterJdbcTemplate jdbc;
    private final JsonMapper json;

    DivergenciasDeTabelaJdbc(NamedParameterJdbcTemplate jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public Optional<DivergenciaDeTabela> aberta(UUID clubeId, UUID competicaoId, UUID fonteId) {
        return jdbc
                .query(
                        "SELECT " + COLUNAS + " FROM divergencia_tabela WHERE clube_id = :clube"
                                + " AND competicao_id = :competicao AND fonte_id = :fonte AND situacao = 'ABERTA'",
                        new MapSqlParameterSource()
                                .addValue("clube", clubeId)
                                .addValue("competicao", competicaoId)
                                .addValue("fonte", fonteId),
                        this::mapear)
                .stream()
                .findFirst();
    }

    @Override
    public void salvar(DivergenciaDeTabela d) {
        jdbc.update(
                "INSERT INTO divergencia_tabela (id, clube_id, competicao_id, fonte_id, fonte, coleta_id, chave,"
                        + " diferencas, situacao, detectada_em, superada_em) VALUES (:id, :clube, :competicao,"
                        + " :fonteId, :fonte, :coleta, :chave, CAST(:diferencas AS jsonb), :situacao, :detectada,"
                        + " :superada)",
                new MapSqlParameterSource()
                        .addValue("id", d.id())
                        .addValue("clube", d.clubeId())
                        .addValue("competicao", d.competicaoId())
                        .addValue("fonteId", d.fonteId())
                        .addValue("fonte", d.fonte().length() > 120 ? d.fonte().substring(0, 120) : d.fonte())
                        .addValue("coleta", d.coletaId())
                        .addValue("chave", d.chave())
                        .addValue("diferencas", json.writeValueAsString(d.diferencas()))
                        .addValue("situacao", d.situacao().name())
                        .addValue("detectada", Timestamp.from(d.detectadaEm()))
                        .addValue("superada", d.superadaEm() == null ? null : Timestamp.from(d.superadaEm())));
    }

    @Override
    public void superar(UUID clubeId, UUID id, Instant quando) {
        jdbc.update(
                "UPDATE divergencia_tabela SET situacao = 'SUPERADA', superada_em = :quando"
                        + " WHERE clube_id = :clube AND id = :id AND situacao = 'ABERTA'",
                new MapSqlParameterSource()
                        .addValue("clube", clubeId)
                        .addValue("id", id)
                        .addValue("quando", Timestamp.from(quando)));
    }

    @Override
    public Pagina<DivergenciaDeTabela> abertas(UUID clubeId, PedidoPagina pedido) {
        var p = new MapSqlParameterSource()
                .addValue("clube", clubeId)
                .addValue("limite", pedido.tamanho())
                .addValue("inicio", (long) pedido.pagina() * pedido.tamanho());
        String filtro = " FROM divergencia_tabela WHERE clube_id = :clube AND situacao = 'ABERTA'";
        Long total = jdbc.queryForObject("SELECT count(*)" + filtro, p, Long.class);
        List<DivergenciaDeTabela> itens = jdbc.query(
                "SELECT " + COLUNAS + filtro + " ORDER BY detectada_em DESC, id LIMIT :limite OFFSET :inicio",
                p,
                this::mapear);
        return new Pagina<>(itens, pedido.pagina(), pedido.tamanho(), total == null ? 0 : total);
    }

    private DivergenciaDeTabela mapear(ResultSet rs, int i) throws SQLException {
        Timestamp superada = rs.getTimestamp("superada_em");
        return new DivergenciaDeTabela(
                rs.getObject("id", UUID.class),
                rs.getObject("clube_id", UUID.class),
                rs.getObject("competicao_id", UUID.class),
                rs.getObject("fonte_id", UUID.class),
                rs.getString("fonte"),
                rs.getObject("coleta_id", UUID.class),
                rs.getString("chave"),
                json.readValue(rs.getString("diferencas"), DIFERENCAS),
                DivergenciaDeTabela.Situacao.valueOf(rs.getString("situacao")),
                rs.getTimestamp("detectada_em").toInstant(),
                superada == null ? null : superada.toInstant());
    }
}
