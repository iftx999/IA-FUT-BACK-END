package br.com.gestaofutebol.verificacao.adaptadores.persistencia;

import static br.com.gestaofutebol.compartilhado.dominio.SecaoDeDados.momento;
import static br.com.gestaofutebol.compartilhado.dominio.SecaoDeDados.texto;

import br.com.gestaofutebol.compartilhado.aplicacao.DadosDoAtleta;
import br.com.gestaofutebol.compartilhado.dominio.SecaoDeDados;
import br.com.gestaofutebol.verificacao.dominio.NivelDeConfianca;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** O que fontes públicas disseram do atleta. Não é dado clínico do clube: é o que terceiros publicaram. */
@Repository
@Order(8)
class DadosDoAtletaNosFatos implements DadosDoAtleta {

    private final JdbcTemplate jdbc;

    DadosDoAtletaNosFatos(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<SecaoDeDados> doAtleta(UUID clubeId, UUID atletaId) {
        return List.of(new SecaoDeDados(
                "Publicado por terceiros",
                "Conferir o que a imprensa e outras fontes dizem do atleta.",
                List.of("Quando", "Fonte", "O que diz", "Confiança", "Endereço"),
                jdbc.query(
                        """
                        select v.referencia_em, f.nome as fonte, v.descricao, v.confianca, v.url
                        from fato_verificado v join fonte_dados f on f.id = v.fonte_id
                        where v.clube_id = ? and v.entidade_id = ?
                        order by v.referencia_em desc, v.id
                        """,
                        (rs, i) -> List.of(
                                momento(rs.getTimestamp("referencia_em").toInstant()),
                                rs.getString("fonte"),
                                rs.getString("descricao"),
                                rotulo(NivelDeConfianca.valueOf(rs.getString("confianca"))),
                                texto(rs.getString("url"))),
                        clubeId,
                        atletaId)));
    }

    private static String rotulo(NivelDeConfianca nivel) {
        return switch (nivel) {
            case OFICIAL -> "Oficial";
            case CONFIRMADO_POR_VARIAS -> "Confirmado por várias fontes";
            case RUMOR -> "Não confirmado";
        };
    }

    @Override
    public Set<String> tabelas() {
        return Set.of("fato_verificado");
    }
}
