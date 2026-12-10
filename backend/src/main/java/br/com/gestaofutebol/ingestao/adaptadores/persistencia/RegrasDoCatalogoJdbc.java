package br.com.gestaofutebol.ingestao.adaptadores.persistencia;

import br.com.gestaofutebol.ingestao.dominio.QuemAdicionaFontes;
import br.com.gestaofutebol.ingestao.dominio.RegrasDoCatalogo;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class RegrasDoCatalogoJdbc implements RegrasDoCatalogo {

    private final NamedParameterJdbcTemplate jdbc;

    RegrasDoCatalogoJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<QuemAdicionaFontes> quemAdiciona(UUID clubeId) {
        return jdbc
                .query(
                        "SELECT quem_adiciona FROM regra_catalogo_fontes WHERE clube_id = :clube",
                        Map.of("clube", clubeId),
                        (rs, i) -> QuemAdicionaFontes.valueOf(rs.getString("quem_adiciona")))
                .stream()
                .findFirst();
    }

    @Override
    public void salvar(UUID clubeId, QuemAdicionaFontes quem, UUID usuarioId) {
        jdbc.update(
                "INSERT INTO regra_catalogo_fontes (clube_id, quem_adiciona, atualizado_por)"
                        + " VALUES (:clube, :quem, :usuario)"
                        + " ON CONFLICT (clube_id) DO UPDATE SET quem_adiciona = EXCLUDED.quem_adiciona,"
                        + " atualizado_por = EXCLUDED.atualizado_por, atualizado_em = now()",
                new MapSqlParameterSource()
                        .addValue("clube", clubeId)
                        .addValue("quem", quem.name())
                        .addValue("usuario", usuarioId));
    }
}
