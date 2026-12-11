package br.com.gestaofutebol.privacidade.adaptadores.persistencia;

import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.privacidade.dominio.PedidoDoTitular;
import br.com.gestaofutebol.privacidade.dominio.PedidosDoTitular;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class PedidosDoTitularJdbc implements PedidosDoTitular {

    private final JdbcTemplate jdbc;

    PedidosDoTitularJdbc(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void registrar(PedidoDoTitular p) {
        jdbc.update(
                """
                insert into pedido_do_titular
                    (id, clube_id, atleta_id, tipo, detalhe, recebido_em, prazo, registrado_por, situacao)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                p.id(),
                p.clubeId(),
                p.atletaId(),
                p.tipo().name(),
                p.detalhe(),
                p.recebidoEm(),
                p.prazo(),
                p.registradoPor(),
                p.situacao().name());
    }

    @Override
    public Optional<PedidoDoTitular> porId(UUID clubeId, UUID id) {
        return jdbc
                .query(
                        "select * from pedido_do_titular where clube_id = ? and id = ?",
                        (rs, i) -> mapear(rs),
                        clubeId,
                        id)
                .stream()
                .findFirst();
    }

    @Override
    public Pagina<PedidoDoTitular> listar(UUID clubeId, boolean abertos, PedidoPagina pagina) {
        String filtro = " from pedido_do_titular where clube_id = ? and (situacao = 'ABERTO') = ?";
        String ordem = abertos ? " order by prazo, id" : " order by concluido_em desc, id";
        List<PedidoDoTitular> itens = jdbc.query(
                "select *" + filtro + ordem + " limit ? offset ?",
                (rs, i) -> mapear(rs),
                clubeId,
                abertos,
                pagina.tamanho(),
                (long) pagina.pagina() * pagina.tamanho());
        Long total = jdbc.queryForObject("select count(*)" + filtro, Long.class, clubeId, abertos);
        return new Pagina<>(itens, pagina.pagina(), pagina.tamanho(), total == null ? 0 : total);
    }

    @Override
    public boolean concluir(PedidoDoTitular p) {
        return jdbc.update(
                        """
                        update pedido_do_titular set situacao = ?, resposta = ?, concluido_por = ?, concluido_em = ?
                        where clube_id = ? and id = ? and situacao = 'ABERTO'
                        """,
                        p.situacao().name(),
                        p.resposta(),
                        p.concluidoPor(),
                        Timestamp.from(p.concluidoEm()),
                        p.clubeId(),
                        p.id())
                == 1;
    }

    private static PedidoDoTitular mapear(ResultSet rs) throws SQLException {
        Timestamp concluidoEm = rs.getTimestamp("concluido_em");
        return new PedidoDoTitular(
                rs.getObject("id", UUID.class),
                rs.getObject("clube_id", UUID.class),
                rs.getObject("atleta_id", UUID.class),
                PedidoDoTitular.Tipo.valueOf(rs.getString("tipo")),
                rs.getString("detalhe"),
                rs.getObject("recebido_em", LocalDate.class),
                rs.getObject("prazo", LocalDate.class),
                rs.getObject("registrado_por", UUID.class),
                PedidoDoTitular.Situacao.valueOf(rs.getString("situacao")),
                rs.getString("resposta"),
                rs.getObject("concluido_por", UUID.class),
                concluidoEm == null ? null : concluidoEm.toInstant());
    }
}
