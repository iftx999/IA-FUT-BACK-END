package br.com.gestaofutebol.carga.adaptadores.persistencia;

import static br.com.gestaofutebol.compartilhado.dominio.SecaoDeDados.data;
import static br.com.gestaofutebol.compartilhado.dominio.SecaoDeDados.momento;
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
@Order(4)
class DadosDoAtletaNaCarga implements DadosDoAtleta {

    private final JdbcTemplate jdbc;

    DadosDoAtletaNaCarga(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<SecaoDeDados> doAtleta(UUID clubeId, UUID atletaId) {
        return List.of(
                new SecaoDeDados(
                        "Carga de treino",
                        "Acompanhar o esforço e prevenir desgaste.",
                        List.of("Data", "Sessão", "Minutos", "Carga", "Esforço percebido", "Lançamento"),
                        jdbc.query(
                                """
                                select * from carga_treino where clube_id = ? and atleta_id = ?
                                order by data desc, sessao desc
                                """,
                                (rs, i) -> List.of(
                                        data(rs.getObject("data", LocalDate.class)),
                                        rs.getString("sessao"),
                                        rs.getString("minutos"),
                                        rs.getString("carga").replace('.', ','),
                                        texto(rs.getObject("pse")),
                                        "CSV".equals(rs.getString("origem")) ? "Arquivo" : "Manual"),
                                clubeId,
                                atletaId)),
                new SecaoDeDados(
                        "Substituições",
                        "Calcular os minutos jogados.",
                        List.of("Jogo", "Data", "Minuto", "Movimento"),
                        jdbc.query(
                                """
                                select m.nome || ' x ' || v.nome as jogo, p.data_hora, s.minuto,
                                       s.entra_atleta_id = ? as entrou
                                from substituicao s
                                join partida p on p.id = s.partida_id
                                join time_futebol m on m.id = p.mandante_id
                                join time_futebol v on v.id = p.visitante_id
                                where s.clube_id = ? and ? in (s.entra_atleta_id, s.sai_atleta_id)
                                order by p.data_hora desc, s.minuto
                                """,
                                (rs, i) -> List.of(
                                        rs.getString("jogo"),
                                        momento(rs.getTimestamp("data_hora").toInstant()),
                                        rs.getString("minuto"),
                                        rs.getBoolean("entrou") ? "Entrou" : "Saiu"),
                                atletaId,
                                clubeId,
                                atletaId)));
    }

    @Override
    public Set<String> tabelas() {
        return Set.of("carga_treino", "substituicao");
    }
}
