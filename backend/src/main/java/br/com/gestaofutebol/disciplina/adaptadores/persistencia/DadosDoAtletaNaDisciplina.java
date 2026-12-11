package br.com.gestaofutebol.disciplina.adaptadores.persistencia;

import static br.com.gestaofutebol.compartilhado.dominio.SecaoDeDados.codigo;
import static br.com.gestaofutebol.compartilhado.dominio.SecaoDeDados.momento;
import static br.com.gestaofutebol.compartilhado.dominio.SecaoDeDados.texto;

import br.com.gestaofutebol.compartilhado.aplicacao.DadosDoAtleta;
import br.com.gestaofutebol.compartilhado.dominio.SecaoDeDados;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@Order(2)
class DadosDoAtletaNaDisciplina implements DadosDoAtleta {

    private final JdbcTemplate jdbc;

    DadosDoAtletaNaDisciplina(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<SecaoDeDados> doAtleta(UUID clubeId, UUID atletaId) {
        return List.of(new SecaoDeDados(
                "Cartões",
                "Controlar pendurados e suspensões.",
                List.of("Jogo", "Data", "Cartão", "Minuto"),
                jdbc.query(
                        """
                        select m.nome || ' x ' || v.nome as jogo, p.data_hora, c.tipo, c.minuto
                        from cartao c
                        join partida p on p.id = c.partida_id
                        join time_futebol m on m.id = p.mandante_id
                        join time_futebol v on v.id = p.visitante_id
                        where c.clube_id = ? and c.atleta_id = ?
                        order by p.data_hora desc, c.minuto, c.id
                        """,
                        (rs, i) -> List.of(
                                rs.getString("jogo"),
                                momento(rs.getTimestamp("data_hora").toInstant()),
                                codigo(rs.getString("tipo")),
                                texto(rs.getObject("minuto"))),
                        clubeId,
                        atletaId)));
    }

    @Override
    public Set<String> tabelas() {
        return Set.of("cartao");
    }
}
