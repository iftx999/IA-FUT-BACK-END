package br.com.gestaofutebol.importacao.adaptadores.persistencia;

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
@Order(7)
class DadosDoAtletaNaImportacao implements DadosDoAtleta {

    private final JdbcTemplate jdbc;

    DadosDoAtletaNaImportacao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<SecaoDeDados> doAtleta(UUID clubeId, UUID atletaId) {
        return List.of(new SecaoDeDados(
                "Identificação em fontes externas",
                "Reconhecer o atleta nos dados esportivos que o clube recebe de terceiros.",
                List.of("Fonte", "Nome na fonte", "Código na fonte", "Ligado em"),
                jdbc.query(
                        """
                        select f.nome as fonte, e.nome_na_fonte, e.id_externo, coalesce(e.resolvida_em, e.criada_em) as quando
                        from equivalencia_externa e join fonte_dados f on f.id = e.fonte_id
                        where e.clube_id = ? and e.tipo = 'ATLETA' and e.situacao = 'LIGADA' and e.entidade_id = ?
                        order by f.nome, e.id_externo
                        """,
                        (rs, i) -> List.of(
                                rs.getString("fonte"),
                                texto(rs.getString("nome_na_fonte")),
                                rs.getString("id_externo"),
                                momento(rs.getTimestamp("quando").toInstant())),
                        clubeId,
                        atletaId)));
    }

    @Override
    public Set<String> tabelas() {
        return Set.of("equivalencia_externa");
    }
}
