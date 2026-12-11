package br.com.gestaofutebol.medico.adaptadores.persistencia;

import static br.com.gestaofutebol.compartilhado.dominio.SecaoDeDados.momento;

import br.com.gestaofutebol.compartilhado.aplicacao.DadosDoAtleta;
import br.com.gestaofutebol.compartilhado.dominio.SecaoDeDados;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Só a trilha de quem leu o dado clínico, que não tem conteúdo clínico. Lesões e tratamentos nunca passam
 * por aqui: o atleta os recebe do MEDICO (ADR 0006).
 */
@Repository
@Order(9)
class DadosDoAtletaNaAuditoriaMedica implements DadosDoAtleta {

    private final JdbcTemplate jdbc;

    DadosDoAtletaNaAuditoriaMedica(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<SecaoDeDados> doAtleta(UUID clubeId, UUID atletaId) {
        return List.of(new SecaoDeDados(
                "Leituras do prontuário",
                "Controlar quem leu os dados de saúde.",
                List.of("Quando", "Quem leu"),
                jdbc.query(
                        """
                        select a.acessado_em, u.nome from acesso_dado_medico a join usuario u on u.id = a.usuario_id
                        where a.clube_id = ? and a.atleta_id = ? order by a.acessado_em desc, a.id
                        """,
                        (rs, i) ->
                                List.of(momento(rs.getTimestamp("acessado_em").toInstant()), rs.getString("nome")),
                        clubeId,
                        atletaId)));
    }

    @Override
    public Set<String> tabelas() {
        return Set.of("acesso_dado_medico");
    }
}
