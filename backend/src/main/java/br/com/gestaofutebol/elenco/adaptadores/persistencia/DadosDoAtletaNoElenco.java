package br.com.gestaofutebol.elenco.adaptadores.persistencia;

import static br.com.gestaofutebol.compartilhado.dominio.SecaoDeDados.codigo;
import static br.com.gestaofutebol.compartilhado.dominio.SecaoDeDados.data;
import static br.com.gestaofutebol.compartilhado.dominio.SecaoDeDados.momento;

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
@Order(1)
class DadosDoAtletaNoElenco implements DadosDoAtleta {

    private final JdbcTemplate jdbc;

    DadosDoAtletaNoElenco(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<SecaoDeDados> doAtleta(UUID clubeId, UUID atletaId) {
        return List.of(
                new SecaoDeDados(
                        "Cadastro",
                        "Identificar o atleta e montar o elenco.",
                        List.of("Nome", "Posição", "Nascimento", "Situação", "Cadastrado em", "Última mudança"),
                        jdbc.query(
                                "select * from atleta where clube_id = ? and id = ?",
                                (rs, i) -> List.of(
                                        rs.getString("nome"),
                                        codigo(rs.getString("posicao")),
                                        data(rs.getObject("data_nascimento", LocalDate.class)),
                                        rs.getBoolean("ativo") ? "Ativo" : "Inativo",
                                        momento(rs.getTimestamp("criado_em").toInstant()),
                                        momento(rs.getTimestamp("atualizado_em").toInstant())),
                                clubeId,
                                atletaId)),
                new SecaoDeDados(
                        "Contrato",
                        "Acompanhar o período do vínculo com o clube.",
                        List.of("Início", "Fim", "Última mudança"),
                        jdbc.query(
                                "select * from contrato where clube_id = ? and atleta_id = ?",
                                (rs, i) -> List.of(
                                        data(rs.getObject("inicio", LocalDate.class)),
                                        data(rs.getObject("fim", LocalDate.class)),
                                        momento(rs.getTimestamp("atualizado_em").toInstant())),
                                clubeId,
                                atletaId)));
    }

    @Override
    public Set<String> tabelas() {
        return Set.of("atleta", "contrato");
    }
}
