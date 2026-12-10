package br.com.gestaofutebol.importacao.adaptadores.persistencia;

import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.importacao.dominio.Equivalencia;
import br.com.gestaofutebol.importacao.dominio.Equivalencias;
import br.com.gestaofutebol.importacao.dominio.SituacaoDaEquivalencia;
import br.com.gestaofutebol.importacao.dominio.TipoDeEntidade;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class EquivalenciasJdbc implements Equivalencias {

    private static final String COLUNAS = "id, clube_id, fonte_id, tipo, id_externo, nome_na_fonte, entidade_id,"
            + " situacao, candidatos, automatica, criada_em, resolvida_em, resolvida_por";

    private final NamedParameterJdbcTemplate jdbc;

    EquivalenciasJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Equivalencia> porChave(UUID clubeId, UUID fonteId, TipoDeEntidade tipo, String idExterno) {
        return jdbc
                .query(
                        "SELECT " + COLUNAS + " FROM equivalencia_externa WHERE clube_id = :clube AND fonte_id ="
                                + " :fonte AND tipo = :tipo AND id_externo = :externo",
                        new MapSqlParameterSource()
                                .addValue("clube", clubeId)
                                .addValue("fonte", fonteId)
                                .addValue("tipo", tipo.name())
                                .addValue("externo", idExterno),
                        (rs, i) -> mapear(rs))
                .stream()
                .findFirst();
    }

    @Override
    public Optional<Equivalencia> porId(UUID clubeId, UUID id) {
        return jdbc
                .query(
                        "SELECT " + COLUNAS + " FROM equivalencia_externa WHERE clube_id = :clube AND id = :id",
                        new MapSqlParameterSource().addValue("clube", clubeId).addValue("id", id),
                        (rs, i) -> mapear(rs))
                .stream()
                .findFirst();
    }

    @Override
    public Equivalencia salvar(Equivalencia e) {
        jdbc.update(
                "INSERT INTO equivalencia_externa (" + COLUNAS + ") VALUES (:id, :clube, :fonte, :tipo, :externo,"
                        + " :nome, :entidade, :situacao, :candidatos, :automatica, :criada, :resolvida, :por)"
                        + " ON CONFLICT (fonte_id, tipo, id_externo) DO UPDATE SET nome_na_fonte ="
                        + " EXCLUDED.nome_na_fonte, entidade_id = EXCLUDED.entidade_id, situacao = EXCLUDED.situacao,"
                        + " candidatos = EXCLUDED.candidatos, automatica = EXCLUDED.automatica, resolvida_em ="
                        + " EXCLUDED.resolvida_em, resolvida_por = EXCLUDED.resolvida_por",
                new MapSqlParameterSource()
                        .addValue("id", e.id())
                        .addValue("clube", e.clubeId())
                        .addValue("fonte", e.fonteId())
                        .addValue("tipo", e.tipo().name())
                        .addValue("externo", e.idExterno())
                        .addValue("nome", e.nomeNaFonte())
                        .addValue("entidade", e.entidadeId())
                        .addValue("situacao", e.situacao().name())
                        .addValue(
                                "candidatos",
                                e.candidatos().isEmpty()
                                        ? null
                                        : e.candidatos().stream()
                                                .map(UUID::toString)
                                                .collect(Collectors.joining(",")))
                        .addValue("automatica", e.automatica())
                        .addValue("criada", Timestamp.from(e.criadaEm()))
                        .addValue("resolvida", e.resolvidaEm() == null ? null : Timestamp.from(e.resolvidaEm()))
                        .addValue("por", e.resolvidaPor()));
        return porChave(e.clubeId(), e.fonteId(), e.tipo(), e.idExterno()).orElseThrow();
    }

    @Override
    public List<Equivalencia> ligadas(UUID clubeId, UUID fonteId, TipoDeEntidade tipo) {
        return jdbc.query(
                "SELECT " + COLUNAS + " FROM equivalencia_externa WHERE clube_id = :clube AND fonte_id = :fonte"
                        + " AND tipo = :tipo AND situacao = 'LIGADA' ORDER BY criada_em",
                new MapSqlParameterSource()
                        .addValue("clube", clubeId)
                        .addValue("fonte", fonteId)
                        .addValue("tipo", tipo.name()),
                (rs, i) -> mapear(rs));
    }

    @Override
    public Pagina<Equivalencia> pendentes(UUID clubeId, PedidoPagina pedido) {
        var parametros = new MapSqlParameterSource()
                .addValue("clube", clubeId)
                .addValue("limite", pedido.tamanho())
                .addValue("inicio", (long) pedido.pagina() * pedido.tamanho());
        List<Equivalencia> itens = jdbc.query(
                "SELECT " + COLUNAS + " FROM equivalencia_externa WHERE clube_id = :clube AND situacao = 'PENDENTE'"
                        + " ORDER BY criada_em, id LIMIT :limite OFFSET :inicio",
                parametros,
                (rs, i) -> mapear(rs));
        return new Pagina<>(itens, pedido.pagina(), pedido.tamanho(), contarPendentes(clubeId));
    }

    @Override
    public long contarPendentes(UUID clubeId) {
        Long n = jdbc.queryForObject(
                "SELECT count(*) FROM equivalencia_externa WHERE clube_id = :clube AND situacao = 'PENDENTE'",
                new MapSqlParameterSource("clube", clubeId),
                Long.class);
        return n == null ? 0 : n;
    }

    private static Equivalencia mapear(ResultSet rs) throws SQLException {
        String candidatos = rs.getString("candidatos");
        return new Equivalencia(
                rs.getObject("id", UUID.class),
                rs.getObject("clube_id", UUID.class),
                rs.getObject("fonte_id", UUID.class),
                TipoDeEntidade.valueOf(rs.getString("tipo")),
                rs.getString("id_externo"),
                rs.getString("nome_na_fonte"),
                rs.getObject("entidade_id", UUID.class),
                SituacaoDaEquivalencia.valueOf(rs.getString("situacao")),
                candidatos == null
                        ? List.of()
                        : Arrays.stream(candidatos.split(","))
                                .map(UUID::fromString)
                                .toList(),
                rs.getBoolean("automatica"),
                instante(rs.getTimestamp("criada_em")),
                instante(rs.getTimestamp("resolvida_em")),
                rs.getObject("resolvida_por", UUID.class));
    }

    private static Instant instante(Timestamp t) {
        return t == null ? null : t.toInstant();
    }
}
