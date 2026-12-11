package br.com.gestaofutebol.alertas.adaptadores.persistencia;

import static br.com.gestaofutebol.compartilhado.dominio.SecaoDeDados.momento;

import br.com.gestaofutebol.compartilhado.aplicacao.DadosDoAtleta;
import br.com.gestaofutebol.compartilhado.dominio.SecaoDeDados;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@Order(6)
class DadosDoAtletaNosAlertas implements DadosDoAtleta {

    private final JdbcTemplate jdbc;

    DadosDoAtletaNosAlertas(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<SecaoDeDados> doAtleta(UUID clubeId, UUID atletaId) {
        // O mesmo aviso vai para várias pessoas: aqui ele aparece uma vez, com quantas receberam.
        return List.of(new SecaoDeDados(
                "Avisos enviados à equipe",
                "Informar a equipe sobre cartões, suspensão, disponibilidade e fadiga.",
                List.of("Quando", "Aviso", "Mensagem", "Pessoas avisadas"),
                jdbc.query(
                        """
                        select min(criada_em) as quando, titulo, mensagem, count(*) as pessoas
                        from notificacao where clube_id = ? and atleta_id = ?
                        group by chave, titulo, mensagem order by quando desc, titulo
                        """,
                        (rs, i) -> List.of(
                                momento(rs.getTimestamp("quando").toInstant()),
                                rs.getString("titulo"),
                                rs.getString("mensagem"),
                                rs.getString("pessoas")),
                        clubeId,
                        atletaId)));
    }

    @Override
    public Set<String> tabelas() {
        return Set.of("notificacao");
    }
}
