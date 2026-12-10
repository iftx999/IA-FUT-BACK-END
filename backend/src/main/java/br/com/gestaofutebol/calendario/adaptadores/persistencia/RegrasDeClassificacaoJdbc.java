package br.com.gestaofutebol.calendario.adaptadores.persistencia;

import br.com.gestaofutebol.calendario.dominio.CorDaZona;
import br.com.gestaofutebol.calendario.dominio.CriterioDeDesempate;
import br.com.gestaofutebol.calendario.dominio.RegrasDaClassificacao;
import br.com.gestaofutebol.calendario.dominio.RegrasDeClassificacao;
import br.com.gestaofutebol.calendario.dominio.ZonaDaTabela;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class RegrasDeClassificacaoJdbc implements RegrasDeClassificacao {

    private final NamedParameterJdbcTemplate jdbc;

    RegrasDeClassificacaoJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<RegrasDaClassificacao> daCompeticao(UUID clubeId, UUID competicaoId) {
        Map<String, Object> chave = Map.of("clube", clubeId, "competicao", competicaoId);
        List<String> criterios = jdbc.queryForList(
                "SELECT criterios FROM regra_classificacao WHERE clube_id = :clube AND competicao_id = :competicao",
                chave,
                String.class);
        if (criterios.isEmpty()) {
            return Optional.empty();
        }
        List<ZonaDaTabela> zonas = jdbc.query(
                "SELECT inicio, fim, nome, cor FROM zona_classificacao"
                        + " WHERE clube_id = :clube AND competicao_id = :competicao ORDER BY inicio",
                chave,
                (rs, i) -> new ZonaDaTabela(
                        rs.getInt("inicio"),
                        rs.getInt("fim"),
                        rs.getString("nome"),
                        CorDaZona.valueOf(rs.getString("cor"))));
        return Optional.of(new RegrasDaClassificacao(clubeId, competicaoId, ler(criterios.getFirst()), zonas));
    }

    @Override
    public RegrasDaClassificacao salvar(RegrasDaClassificacao regras) {
        MapSqlParameterSource p = new MapSqlParameterSource()
                .addValue("clube", regras.clubeId())
                .addValue("competicao", regras.competicaoId())
                .addValue(
                        "criterios", regras.criterios().stream().map(Enum::name).collect(Collectors.joining(",")));
        jdbc.update(
                "INSERT INTO regra_classificacao (competicao_id, clube_id, criterios) VALUES (:competicao, :clube, :criterios)"
                        + " ON CONFLICT (competicao_id) DO UPDATE SET criterios = EXCLUDED.criterios, atualizado_em = now()",
                p);
        jdbc.update("DELETE FROM zona_classificacao WHERE clube_id = :clube AND competicao_id = :competicao", p);
        for (ZonaDaTabela z : regras.zonas()) {
            jdbc.update(
                    "INSERT INTO zona_classificacao (competicao_id, clube_id, inicio, fim, nome, cor)"
                            + " VALUES (:competicao, :clube, :inicio, :fim, :nome, :cor)",
                    new MapSqlParameterSource(p.getValues())
                            .addValue("inicio", z.inicio())
                            .addValue("fim", z.fim())
                            .addValue("nome", z.nome())
                            .addValue("cor", z.cor().name()));
        }
        return regras;
    }

    private static List<CriterioDeDesempate> ler(String texto) {
        return texto.isBlank()
                ? List.of()
                : Arrays.stream(texto.split(","))
                        .map(CriterioDeDesempate::valueOf)
                        .toList();
    }
}
