package br.com.gestaofutebol.ingestao.adaptadores.persistencia;

import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.ingestao.dominio.AcaoNaColeta;
import br.com.gestaofutebol.ingestao.dominio.AcoesNaColeta;
import br.com.gestaofutebol.ingestao.dominio.TipoDeAcao;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class AcoesNaColetaJdbc implements AcoesNaColeta {

    private static final int TAMANHO_MAXIMO_DESCRICAO = 300;

    private final NamedParameterJdbcTemplate jdbc;

    AcoesNaColetaJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void registrar(UUID clubeId, UUID usuarioId, TipoDeAcao tipo, UUID alvoId, String descricao, Instant agora) {
        String texto = descricao.length() > TAMANHO_MAXIMO_DESCRICAO
                ? descricao.substring(0, TAMANHO_MAXIMO_DESCRICAO)
                : descricao;
        jdbc.update(
                "INSERT INTO acao_na_coleta (id, clube_id, usuario_id, tipo, alvo_id, descricao, feita_em)"
                        + " VALUES (:id, :clube, :usuario, :tipo, :alvo, :descricao, :agora)",
                new MapSqlParameterSource()
                        .addValue("id", UUID.randomUUID())
                        .addValue("clube", clubeId)
                        .addValue("usuario", usuarioId)
                        .addValue("tipo", tipo.name())
                        .addValue("alvo", alvoId)
                        .addValue("descricao", texto)
                        .addValue("agora", Timestamp.from(agora)));
    }

    @Override
    public Pagina<AcaoNaColeta> listar(UUID clubeId, PedidoPagina pedido) {
        var p = new MapSqlParameterSource()
                .addValue("clube", clubeId)
                .addValue("limite", pedido.tamanho())
                .addValue("inicio", (long) pedido.pagina() * pedido.tamanho());
        Long total = jdbc.queryForObject("SELECT count(*) FROM acao_na_coleta WHERE clube_id = :clube", p, Long.class);
        List<AcaoNaColeta> itens = jdbc.query(
                "SELECT a.id, a.usuario_id, u.nome AS usuario, a.tipo, a.alvo_id, a.descricao, a.feita_em"
                        + " FROM acao_na_coleta a JOIN usuario u ON u.id = a.usuario_id WHERE a.clube_id = :clube"
                        + " ORDER BY a.feita_em DESC, a.id LIMIT :limite OFFSET :inicio",
                p,
                (rs, i) -> new AcaoNaColeta(
                        rs.getObject("id", UUID.class),
                        rs.getObject("usuario_id", UUID.class),
                        rs.getString("usuario"),
                        TipoDeAcao.valueOf(rs.getString("tipo")),
                        rs.getObject("alvo_id", UUID.class),
                        rs.getString("descricao"),
                        rs.getTimestamp("feita_em").toInstant()));
        return new Pagina<>(itens, pedido.pagina(), pedido.tamanho(), total == null ? 0 : total);
    }
}
