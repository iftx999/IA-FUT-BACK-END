package br.com.gestaofutebol.privacidade.adaptadores.persistencia;

import static br.com.gestaofutebol.compartilhado.dominio.SecaoDeDados.codigo;
import static br.com.gestaofutebol.compartilhado.dominio.SecaoDeDados.data;
import static br.com.gestaofutebol.compartilhado.dominio.SecaoDeDados.texto;

import br.com.gestaofutebol.compartilhado.aplicacao.DadosDoAtleta;
import br.com.gestaofutebol.compartilhado.dominio.SecaoDeDados;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@Order(10)
class DadosDoAtletaNosPedidos implements DadosDoAtleta {

    private final JdbcTemplate jdbc;

    DadosDoAtletaNosPedidos(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<SecaoDeDados> doAtleta(UUID clubeId, UUID atletaId) {
        return List.of(new SecaoDeDados(
                "Pedidos sobre os próprios dados",
                "Responder ao atleta no prazo e comprovar a resposta.",
                List.of("Recebido em", "Pedido", "Detalhe", "Situação", "Resposta"),
                jdbc.query(
                        """
                        select * from pedido_do_titular where clube_id = ? and atleta_id = ?
                        order by recebido_em desc, id
                        """,
                        (rs, i) -> List.of(
                                data(rs.getObject("recebido_em", LocalDate.class)),
                                "ACESSO".equals(rs.getString("tipo")) ? "Cópia dos dados" : "Correção",
                                texto(rs.getString("detalhe")),
                                codigo(rs.getString("situacao")),
                                texto(rs.getString("resposta"))),
                        clubeId,
                        atletaId)));
    }

    @Override
    public Set<String> tabelas() {
        return Set.of("pedido_do_titular");
    }
}
