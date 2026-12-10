package br.com.gestaofutebol.fadiga.adaptadores.persistencia;

import br.com.gestaofutebol.fadiga.dominio.ConfiguracaoDeFadiga;
import br.com.gestaofutebol.fadiga.dominio.ConfiguracoesDeFadiga;
import br.com.gestaofutebol.fadiga.dominio.NivelDeFadiga;
import br.com.gestaofutebol.fadiga.dominio.RegraDeFadiga;
import br.com.gestaofutebol.fadiga.dominio.TipoDeRegra;
import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class ConfiguracoesDeFadigaJdbc implements ConfiguracoesDeFadiga {

    private final NamedParameterJdbcTemplate jdbc;

    ConfiguracoesDeFadigaJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<ConfiguracaoDeFadiga> doClube(UUID clubeId) {
        Map<String, Object> chave = Map.of("clube", clubeId);
        record Cabecalho(UUID por, Timestamp em) {}
        List<Cabecalho> cabecalho = jdbc.query(
                "SELECT atualizada_por, atualizada_em FROM configuracao_fadiga WHERE clube_id = :clube",
                chave,
                (rs, i) -> new Cabecalho(rs.getObject("atualizada_por", UUID.class), rs.getTimestamp("atualizada_em")));
        if (cabecalho.isEmpty()) {
            return Optional.empty();
        }
        List<RegraDeFadiga> regras = jdbc.query(
                "SELECT tipo, janela_dias, limite, nivel, ativa FROM regra_fadiga WHERE clube_id = :clube ORDER BY ordem",
                chave,
                (rs, i) -> new RegraDeFadiga(
                        TipoDeRegra.valueOf(rs.getString("tipo")),
                        rs.getObject("janela_dias", Integer.class),
                        rs.getBigDecimal("limite"),
                        NivelDeFadiga.valueOf(rs.getString("nivel")),
                        rs.getBoolean("ativa")));
        Cabecalho c = cabecalho.getFirst();
        return Optional.of(new ConfiguracaoDeFadiga(regras, false, c.em().toInstant(), c.por()));
    }

    @Override
    public void salvar(UUID clubeId, ConfiguracaoDeFadiga configuracao) {
        var p = new MapSqlParameterSource()
                .addValue("clube", clubeId)
                .addValue("por", configuracao.atualizadaPor())
                .addValue("em", Timestamp.from(configuracao.atualizadaEm()));
        jdbc.update(
                "INSERT INTO configuracao_fadiga (clube_id, atualizada_por, atualizada_em) VALUES (:clube, :por, :em)"
                        + " ON CONFLICT (clube_id) DO UPDATE SET atualizada_por = EXCLUDED.atualizada_por,"
                        + " atualizada_em = EXCLUDED.atualizada_em",
                p);
        jdbc.update("DELETE FROM regra_fadiga WHERE clube_id = :clube", p);
        List<RegraDeFadiga> regras = configuracao.regras();
        jdbc.batchUpdate(
                "INSERT INTO regra_fadiga (id, clube_id, ordem, tipo, janela_dias, limite, nivel, ativa)"
                        + " VALUES (:id, :clube, :ordem, :tipo, :janela, :limite, :nivel, :ativa)",
                IntStream.range(0, regras.size())
                        .mapToObj(i -> new MapSqlParameterSource()
                                .addValue("id", UUID.randomUUID())
                                .addValue("clube", clubeId)
                                .addValue("ordem", i)
                                .addValue("tipo", regras.get(i).tipo().name())
                                .addValue("janela", regras.get(i).janelaDias())
                                .addValue("limite", regras.get(i).limite())
                                .addValue("nivel", regras.get(i).nivel().name())
                                .addValue("ativa", regras.get(i).ativa()))
                        .toArray(MapSqlParameterSource[]::new));
    }
}
