package br.com.gestaofutebol.adversario.adaptadores.persistencia;

import br.com.gestaofutebol.adversario.dominio.EscalacaoProvavel;
import br.com.gestaofutebol.adversario.dominio.EscalacoesVistas;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class EscalacoesVistasJdbc implements EscalacoesVistas {

    private final JdbcTemplate jdbc;

    EscalacoesVistasJdbc(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void travar(UUID clubeId, UUID partidaId) {
        jdbc.query(
                "SELECT id FROM partida WHERE id = ? AND clube_id = ? FOR NO KEY UPDATE", rs -> {}, partidaId, clubeId);
    }

    @Override
    public Optional<Vista> ultima(UUID clubeId, UUID partidaId) {
        return jdbc
                .query(
                        "SELECT versao, formacao, titulares FROM escalacao_provavel_vista"
                                + " WHERE clube_id = ? AND partida_id = ? ORDER BY versao DESC LIMIT 1",
                        (rs, i) -> new Vista(
                                rs.getInt("versao"),
                                new EscalacaoProvavel.Resumo(rs.getString("formacao"), List.of((String[])
                                        rs.getArray("titulares").getArray()))),
                        clubeId,
                        partidaId)
                .stream()
                .findFirst();
    }

    @Override
    public void gravar(UUID clubeId, UUID partidaId, Vista vista, Instant quando) {
        jdbc.update(con -> {
            var ps = con.prepareStatement(
                    "INSERT INTO escalacao_provavel_vista (id, clube_id, partida_id, versao, formacao, titulares,"
                            + " vista_em) VALUES (?, ?, ?, ?, ?, ?, ?)");
            ps.setObject(1, UUID.randomUUID());
            ps.setObject(2, clubeId);
            ps.setObject(3, partidaId);
            ps.setInt(4, vista.versao());
            ps.setString(5, vista.resumo().formacao());
            ps.setArray(6, con.createArrayOf("text", vista.resumo().titulares().toArray()));
            ps.setTimestamp(7, Timestamp.from(quando));
            return ps;
        });
    }

    @Override
    public List<UUID> clubesComJogo() {
        return jdbc.queryForList("SELECT * FROM escalacao_provavel_clubes_com_jogo()", UUID.class);
    }
}
