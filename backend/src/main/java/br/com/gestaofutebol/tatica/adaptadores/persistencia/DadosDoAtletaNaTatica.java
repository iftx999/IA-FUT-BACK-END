package br.com.gestaofutebol.tatica.adaptadores.persistencia;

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
@Order(3)
class DadosDoAtletaNaTatica implements DadosDoAtleta {

    private final JdbcTemplate jdbc;

    DadosDoAtletaNaTatica(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<SecaoDeDados> doAtleta(UUID clubeId, UUID atletaId) {
        // As duas versões da escalação entram: a de estudo também é dado guardado sobre o atleta.
        return List.of(new SecaoDeDados(
                "Escalações",
                "Montar o time de cada jogo e calcular os minutos jogados.",
                List.of("Jogo", "Data", "Formação", "Papel", "Versão", "Movimentos desenhados"),
                jdbc.query(
                        """
                        select m.nome || ' x ' || v.nome as jogo, p.data_hora, e.formacao, ea.titular, e.versao, e.principal,
                               (select count(*) from escalacao_seta s
                                where s.escalacao_id = e.id and s.atleta_id = ea.atleta_id) as setas
                        from escalacao_atleta ea
                        join escalacao e on e.id = ea.escalacao_id
                        join partida p on p.id = e.partida_id
                        join time_futebol m on m.id = p.mandante_id
                        join time_futebol v on v.id = p.visitante_id
                        where ea.clube_id = ? and ea.atleta_id = ?
                        order by p.data_hora desc, e.versao
                        """,
                        (rs, i) -> List.of(
                                rs.getString("jogo"),
                                momento(rs.getTimestamp("data_hora").toInstant()),
                                rs.getString("formacao"),
                                rs.getBoolean("titular") ? "Titular" : "Reserva",
                                rs.getString("versao") + (rs.getBoolean("principal") ? " (do jogo)" : " (estudo)"),
                                rs.getString("setas")),
                        clubeId,
                        atletaId)));
    }

    @Override
    public Set<String> tabelas() {
        return Set.of("escalacao_atleta", "escalacao_seta");
    }
}
