package br.com.gestaofutebol.fadiga.adaptadores.persistencia;

import static br.com.gestaofutebol.compartilhado.dominio.SecaoDeDados.momento;

import br.com.gestaofutebol.compartilhado.aplicacao.DadosDoAtleta;
import br.com.gestaofutebol.compartilhado.dominio.SecaoDeDados;
import br.com.gestaofutebol.fadiga.dominio.NivelDeFadiga;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@Order(5)
class DadosDoAtletaNaFadiga implements DadosDoAtleta {

    private final JdbcTemplate jdbc;

    DadosDoAtletaNaFadiga(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<SecaoDeDados> doAtleta(UUID clubeId, UUID atletaId) {
        return List.of(new SecaoDeDados(
                "Nível de fadiga",
                "Avisar a preparação física quando o desgaste sobe. Calculado por regras do clube, a partir dos"
                        + " minutos jogados e da carga de treino.",
                List.of("Nível", "Desde"),
                jdbc.query(
                        "select * from fadiga_atleta where clube_id = ? and atleta_id = ?",
                        (rs, i) -> List.of(
                                rotulo(NivelDeFadiga.valueOf(rs.getString("nivel"))),
                                momento(rs.getTimestamp("desde").toInstant())),
                        clubeId,
                        atletaId)));
    }

    private static String rotulo(NivelDeFadiga nivel) {
        return switch (nivel) {
            case NAO_CALCULADO -> "Não calculado";
            case BAIXA -> "Baixa";
            case MEDIA -> "Média";
            case ALTA -> "Alta";
        };
    }

    @Override
    public Set<String> tabelas() {
        return Set.of("fadiga_atleta");
    }
}
