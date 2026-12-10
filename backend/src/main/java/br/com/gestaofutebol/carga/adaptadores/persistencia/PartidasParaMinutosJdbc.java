package br.com.gestaofutebol.carga.adaptadores.persistencia;

import br.com.gestaofutebol.carga.dominio.DadosDaPartida;
import br.com.gestaofutebol.carga.dominio.PartidasParaMinutos;
import br.com.gestaofutebol.carga.dominio.Substituicao;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;

/** Lê partida, escalação, substituições e vermelhos em quatro consultas, para qualquer número de jogos. */
@Repository
class PartidasParaMinutosJdbc implements PartidasParaMinutos {

    private final NamedParameterJdbcTemplate jdbc;

    PartidasParaMinutosJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private record Cabecalho(
            UUID id,
            Instant dataHora,
            String adversario,
            DadosDaPartida.Situacao situacao,
            boolean comEscalacao,
            Integer duracao) {}

    @Override
    public Optional<DadosDaPartida> daPartida(UUID clubeId, UUID partidaId) {
        List<Cabecalho> cabecalhos =
                cabecalhos(clubeId, " AND p.id = :partida", new MapSqlParameterSource("partida", partidaId));
        return completar(clubeId, cabecalhos).stream().findFirst();
    }

    @Override
    public List<DadosDaPartida> encerradasComEscalacao(UUID clubeId, Instant de, Instant ate) {
        List<Cabecalho> cabecalhos = cabecalhos(
                        clubeId,
                        " AND p.situacao = 'ENCERRADA' AND p.data_hora >= :de AND p.data_hora < :ate",
                        new MapSqlParameterSource()
                                .addValue("de", Timestamp.from(de))
                                .addValue("ate", Timestamp.from(ate)))
                .stream()
                .filter(Cabecalho::comEscalacao)
                .toList();
        return completar(clubeId, cabecalhos);
    }

    @Override
    public List<Instant> encerradasSemEscalacao(UUID clubeId, Instant de, Instant ate) {
        return cabecalhos(
                        clubeId,
                        " AND p.situacao = 'ENCERRADA' AND p.data_hora >= :de AND p.data_hora < :ate",
                        new MapSqlParameterSource()
                                .addValue("de", Timestamp.from(de))
                                .addValue("ate", Timestamp.from(ate)))
                .stream()
                .filter(c -> !c.comEscalacao())
                .map(Cabecalho::dataHora)
                .toList();
    }

    @Override
    public void salvarMinutagem(UUID clubeId, UUID partidaId, int duracao, List<Substituicao> substituicoes) {
        var p = new MapSqlParameterSource()
                .addValue("clube", clubeId)
                .addValue("partida", partidaId)
                .addValue("duracao", duracao);
        jdbc.update(
                "INSERT INTO minutagem_partida (partida_id, clube_id, duracao_min) VALUES (:partida, :clube, :duracao)"
                        + " ON CONFLICT (partida_id) DO UPDATE SET duracao_min = EXCLUDED.duracao_min,"
                        + " atualizada_em = now() WHERE minutagem_partida.clube_id = EXCLUDED.clube_id",
                p);
        jdbc.update("DELETE FROM substituicao WHERE clube_id = :clube AND partida_id = :partida", p);
        jdbc.batchUpdate(
                "INSERT INTO substituicao (id, clube_id, partida_id, minuto, sai_atleta_id, entra_atleta_id)"
                        + " VALUES (:id, :clube, :partida, :minuto, :sai, :entra)",
                substituicoes.stream()
                        .map(s -> new MapSqlParameterSource()
                                .addValue("id", UUID.randomUUID())
                                .addValue("clube", clubeId)
                                .addValue("partida", partidaId)
                                .addValue("minuto", s.minuto())
                                .addValue("sai", s.saiId())
                                .addValue("entra", s.entraId()))
                        .toArray(SqlParameterSource[]::new));
    }

    private List<Cabecalho> cabecalhos(UUID clubeId, String filtro, MapSqlParameterSource parametros) {
        parametros.addValue("clube", clubeId);
        return jdbc.query(
                "SELECT p.id, p.data_hora, p.situacao, (e.id IS NOT NULL) AS com_escalacao, m.duracao_min,"
                        + " t.nome AS adversario FROM partida p JOIN clube c ON c.id = p.clube_id"
                        + " JOIN time_futebol t ON t.id = CASE WHEN p.mandante_id = c.time_id THEN p.visitante_id"
                        + " ELSE p.mandante_id END"
                        + " LEFT JOIN escalacao e ON e.partida_id = p.id AND e.clube_id = p.clube_id AND e.principal"
                        + " LEFT JOIN minutagem_partida m ON m.partida_id = p.id AND m.clube_id = p.clube_id"
                        + " WHERE p.clube_id = :clube AND c.time_id IN (p.mandante_id, p.visitante_id)"
                        + filtro
                        + " ORDER BY p.data_hora",
                parametros,
                (rs, i) -> new Cabecalho(
                        rs.getObject("id", UUID.class),
                        rs.getTimestamp("data_hora").toInstant(),
                        rs.getString("adversario"),
                        DadosDaPartida.Situacao.valueOf(rs.getString("situacao")),
                        rs.getBoolean("com_escalacao"),
                        rs.getObject("duracao_min", Integer.class)));
    }

    private List<DadosDaPartida> completar(UUID clubeId, List<Cabecalho> cabecalhos) {
        if (cabecalhos.isEmpty()) {
            return List.of();
        }
        var p = new MapSqlParameterSource()
                .addValue("clube", clubeId)
                .addValue("partidas", cabecalhos.stream().map(Cabecalho::id).toList());
        Map<UUID, List<UUID>> titulares = new HashMap<>();
        Map<UUID, List<UUID>> reservas = new HashMap<>();
        jdbc.query(
                "SELECT e.partida_id, ea.atleta_id, ea.titular FROM escalacao e"
                        + " JOIN escalacao_atleta ea ON ea.escalacao_id = e.id AND ea.clube_id = e.clube_id"
                        + " WHERE e.clube_id = :clube AND e.principal AND e.partida_id IN (:partidas)"
                        + " ORDER BY ea.titular DESC, ea.ordem",
                p,
                rs -> {
                    UUID partida = rs.getObject("partida_id", UUID.class);
                    (rs.getBoolean("titular") ? titulares : reservas)
                            .computeIfAbsent(partida, k -> new ArrayList<>())
                            .add(rs.getObject("atleta_id", UUID.class));
                });
        Map<UUID, List<Substituicao>> substituicoes = new HashMap<>();
        jdbc.query(
                "SELECT partida_id, minuto, sai_atleta_id, entra_atleta_id FROM substituicao"
                        + " WHERE clube_id = :clube AND partida_id IN (:partidas) ORDER BY minuto",
                p,
                rs -> {
                    substituicoes
                            .computeIfAbsent(rs.getObject("partida_id", UUID.class), k -> new ArrayList<>())
                            .add(new Substituicao(
                                    rs.getInt("minuto"),
                                    rs.getObject("sai_atleta_id", UUID.class),
                                    rs.getObject("entra_atleta_id", UUID.class)));
                });
        Map<UUID, Map<UUID, Integer>> expulsoes = new HashMap<>();
        jdbc.query(
                "SELECT partida_id, atleta_id, min(minuto) AS minuto FROM cartao WHERE clube_id = :clube"
                        + " AND partida_id IN (:partidas) AND tipo = 'VERMELHO' AND minuto IS NOT NULL"
                        + " GROUP BY partida_id, atleta_id",
                p,
                rs -> {
                    expulsoes
                            .computeIfAbsent(rs.getObject("partida_id", UUID.class), k -> new HashMap<>())
                            .put(rs.getObject("atleta_id", UUID.class), rs.getInt("minuto"));
                });
        return cabecalhos.stream()
                .map(c -> new DadosDaPartida(
                        c.id(),
                        c.dataHora(),
                        c.adversario(),
                        c.situacao(),
                        c.comEscalacao(),
                        titulares.getOrDefault(c.id(), List.of()),
                        reservas.getOrDefault(c.id(), List.of()),
                        c.duracao(),
                        substituicoes.getOrDefault(c.id(), List.of()),
                        expulsoes.getOrDefault(c.id(), Map.of())))
                .toList();
    }
}
