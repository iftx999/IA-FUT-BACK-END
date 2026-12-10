package br.com.gestaofutebol.adversario.adaptadores.persistencia;

import br.com.gestaofutebol.adversario.dominio.AcessoAoRelatorio;
import br.com.gestaofutebol.adversario.dominio.RegrasDeAcessoAoRelatorio;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class RegrasDeAcessoAoRelatorioJdbc implements RegrasDeAcessoAoRelatorio {

    private final NamedParameterJdbcTemplate jdbc;

    RegrasDeAcessoAoRelatorioJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<AcessoAoRelatorio> doClube(UUID clubeId) {
        List<String> linhas = jdbc.queryForList(
                "SELECT perfis_liberados FROM regra_relatorio_adversario WHERE clube_id = :clube",
                new MapSqlParameterSource("clube", clubeId),
                String.class);
        return linhas.stream().findFirst().map(RegrasDeAcessoAoRelatorioJdbc::ler);
    }

    @Override
    public void salvar(UUID clubeId, AcessoAoRelatorio acesso, UUID atualizadoPor) {
        String perfis =
                acesso.perfisLiberados().stream().map(Perfil::name).sorted().collect(Collectors.joining(","));
        jdbc.update(
                "INSERT INTO regra_relatorio_adversario (clube_id, perfis_liberados, atualizado_por)"
                        + " VALUES (:clube, :perfis, :por)"
                        + " ON CONFLICT (clube_id) DO UPDATE SET perfis_liberados = EXCLUDED.perfis_liberados,"
                        + " atualizado_por = EXCLUDED.atualizado_por, atualizado_em = now()",
                new MapSqlParameterSource()
                        .addValue("clube", clubeId)
                        .addValue("perfis", perfis)
                        .addValue("por", atualizadoPor));
    }

    private static AcessoAoRelatorio ler(String perfis) {
        return new AcessoAoRelatorio(Arrays.stream(perfis.split(","))
                .filter(p -> !p.isBlank())
                .map(Perfil::valueOf)
                .collect(Collectors.toSet()));
    }
}
