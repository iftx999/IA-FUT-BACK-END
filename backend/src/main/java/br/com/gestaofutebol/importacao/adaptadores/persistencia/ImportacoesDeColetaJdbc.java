package br.com.gestaofutebol.importacao.adaptadores.persistencia;

import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.importacao.dominio.ImportacoesDeColeta;
import br.com.gestaofutebol.importacao.dominio.ResultadoDaImportacao;
import java.sql.Timestamp;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class ImportacoesDeColetaJdbc implements ImportacoesDeColeta {

    private static final String COLUNAS = "coleta_id, clube_id, fonte_id, situacao, partidas_importadas,"
            + " partidas_pendentes, cartoes_importados, cartoes_pendentes, cartoes_recusados, erro, processada_em";

    private final NamedParameterJdbcTemplate jdbc;

    ImportacoesDeColetaJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void salvar(ResultadoDaImportacao r) {
        jdbc.update(
                "INSERT INTO importacao_coleta (" + COLUNAS + ") VALUES (:coleta, :clube, :fonte, :situacao,"
                        + " :pi, :pp, :ci, :cp, :cr, :erro, :em) ON CONFLICT (coleta_id) DO UPDATE SET situacao ="
                        + " EXCLUDED.situacao, partidas_importadas = EXCLUDED.partidas_importadas,"
                        + " partidas_pendentes = EXCLUDED.partidas_pendentes, cartoes_importados ="
                        + " EXCLUDED.cartoes_importados, cartoes_pendentes = EXCLUDED.cartoes_pendentes,"
                        + " cartoes_recusados = EXCLUDED.cartoes_recusados, erro = EXCLUDED.erro, processada_em ="
                        + " EXCLUDED.processada_em",
                new MapSqlParameterSource()
                        .addValue("coleta", r.coletaId())
                        .addValue("clube", r.clubeId())
                        .addValue("fonte", r.fonteId())
                        .addValue("situacao", r.situacao().name())
                        .addValue("pi", r.partidasImportadas())
                        .addValue("pp", r.partidasPendentes())
                        .addValue("ci", r.cartoesImportados())
                        .addValue("cp", r.cartoesPendentes())
                        .addValue("cr", r.cartoesRecusados())
                        .addValue("erro", r.erro())
                        .addValue("em", Timestamp.from(r.processadaEm())));
    }

    @Override
    public Pagina<ResultadoDaImportacao> listar(UUID clubeId, PedidoPagina pedido) {
        var parametros = new MapSqlParameterSource()
                .addValue("clube", clubeId)
                .addValue("limite", pedido.tamanho())
                .addValue("inicio", (long) pedido.pagina() * pedido.tamanho());
        Long total = jdbc.queryForObject(
                "SELECT count(*) FROM importacao_coleta WHERE clube_id = :clube", parametros, Long.class);
        List<ResultadoDaImportacao> itens = jdbc.query(
                "SELECT " + COLUNAS + " FROM importacao_coleta WHERE clube_id = :clube ORDER BY processada_em DESC,"
                        + " coleta_id LIMIT :limite OFFSET :inicio",
                parametros,
                (rs, i) -> new ResultadoDaImportacao(
                        rs.getObject("coleta_id", UUID.class),
                        rs.getObject("clube_id", UUID.class),
                        rs.getObject("fonte_id", UUID.class),
                        ResultadoDaImportacao.Situacao.valueOf(rs.getString("situacao")),
                        rs.getInt("partidas_importadas"),
                        rs.getInt("partidas_pendentes"),
                        rs.getInt("cartoes_importados"),
                        rs.getInt("cartoes_pendentes"),
                        rs.getInt("cartoes_recusados"),
                        rs.getString("erro"),
                        rs.getTimestamp("processada_em").toInstant()));
        return new Pagina<>(itens, pedido.pagina(), pedido.tamanho(), total == null ? 0 : total);
    }

    @Override
    public List<UUID> comPendencias(UUID clubeId, UUID fonteId, int limite) {
        return jdbc.queryForList(
                "SELECT coleta_id FROM importacao_coleta WHERE clube_id = :clube AND fonte_id = :fonte AND situacao ="
                        + " 'COM_PENDENCIAS' ORDER BY processada_em DESC LIMIT :limite",
                new MapSqlParameterSource()
                        .addValue("clube", clubeId)
                        .addValue("fonte", fonteId)
                        .addValue("limite", limite),
                UUID.class);
    }
}
