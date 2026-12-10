package br.com.gestaofutebol.carga.adaptadores.persistencia;

import br.com.gestaofutebol.carga.dominio.AtletaDoElenco;
import br.com.gestaofutebol.carga.dominio.ElencoParaCarga;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class ElencoParaCargaJdbc implements ElencoParaCarga {

    private final NamedParameterJdbcTemplate jdbc;

    ElencoParaCargaJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<AtletaDoElenco> ativos(UUID clubeId) {
        return jdbc.query(
                "SELECT id, nome, posicao, nome_busca FROM atleta WHERE clube_id = :clube AND ativo ORDER BY nome_busca",
                Map.of("clube", clubeId),
                (rs, i) -> new AtletaDoElenco(
                        rs.getObject("id", UUID.class),
                        rs.getString("nome"),
                        rs.getString("posicao"),
                        rs.getString("nome_busca")));
    }
}
