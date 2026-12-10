package br.com.gestaofutebol.adversario.adaptadores.persistencia;

import br.com.gestaofutebol.adversario.dominio.ExecucaoAutomatica;
import br.com.gestaofutebol.adversario.dominio.ExecucaoAutomatica.SituacaoDaExecucao;
import br.com.gestaofutebol.adversario.dominio.ExecucoesAutomaticas;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class ExecucoesAutomaticasJdbc implements ExecucoesAutomaticas {

    /** Quanto tempo quem leva uma execução adiante a segura antes de outra instância poder pegá-la. */
    static final Duration TRAVA = Duration.ofMinutes(15);

    private static final String COLUNAS = "id, clube_id, partida_encerrada_id, partida_id, marco_min, situacao,"
            + " coletas, coleta_iniciada_em, relatorio_id, tentativas, ultimo_erro, proxima_tentativa_em,"
            + " avisou_sem_jogo, criada_em";
    private static final String ABERTAS = "('AGUARDANDO_JOGO', 'AGENDADA', 'COLETANDO')";

    private final NamedParameterJdbcTemplate jdbc;

    ExecucoesAutomaticasJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean abrirInicial(UUID clubeId, UUID partidaEncerradaId, Instant agora) {
        return inserir(clubeId, partidaEncerradaId, null, 0, SituacaoDaExecucao.AGUARDANDO_JOGO, agora);
    }

    @Override
    public void agendarRevisao(UUID clubeId, UUID partidaEncerradaId, UUID partidaId, Duration marco, Instant agora) {
        inserir(clubeId, partidaEncerradaId, partidaId, (int) marco.toMinutes(), SituacaoDaExecucao.AGENDADA, agora);
    }

    private boolean inserir(
            UUID clubeId, UUID encerrada, UUID partida, int marco, SituacaoDaExecucao situacao, Instant agora) {
        return jdbc.update(
                        "INSERT INTO relatorio_automatico (id, clube_id, partida_encerrada_id, partida_id, marco_min,"
                                + " situacao, criada_em, atualizada_em) VALUES (:id, :clube, :encerrada, :partida,"
                                + " :marco, :situacao, :agora, :agora) ON CONFLICT DO NOTHING",
                        new MapSqlParameterSource()
                                .addValue("id", UUID.randomUUID())
                                .addValue("clube", clubeId)
                                .addValue("encerrada", encerrada)
                                .addValue("partida", partida)
                                .addValue("marco", marco)
                                .addValue("situacao", situacao.name())
                                .addValue("agora", Timestamp.from(agora)))
                == 1;
    }

    @Override
    public Optional<ExecucaoAutomatica> porId(UUID clubeId, UUID id) {
        return jdbc
                .query(
                        "SELECT " + COLUNAS + " FROM relatorio_automatico WHERE clube_id = :clube AND id = :id",
                        new MapSqlParameterSource().addValue("clube", clubeId).addValue("id", id),
                        ExecucoesAutomaticasJdbc::execucao)
                .stream()
                .findFirst();
    }

    @Override
    public List<ExecucaoAutomatica> abertasParaAvancar(UUID clubeId, Instant agora, int limite) {
        var parametros = new MapSqlParameterSource()
                .addValue("clube", clubeId)
                .addValue("agora", Timestamp.from(agora))
                .addValue("ate", Timestamp.from(agora.plus(TRAVA)))
                .addValue("limite", limite);
        List<ExecucaoAutomatica> abertas = jdbc.query(
                "SELECT " + COLUNAS + " FROM relatorio_automatico WHERE clube_id = :clube AND situacao IN " + ABERTAS
                        + " AND (travada_ate IS NULL OR travada_ate < :agora)"
                        + " AND (proxima_tentativa_em IS NULL OR proxima_tentativa_em <= :agora)"
                        + " ORDER BY criada_em, marco_min DESC LIMIT :limite FOR UPDATE SKIP LOCKED",
                parametros,
                ExecucoesAutomaticasJdbc::execucao);
        if (!abertas.isEmpty()) {
            jdbc.update(
                    "UPDATE relatorio_automatico SET travada_ate = :ate WHERE id IN (:ids)",
                    parametros.addValue(
                            "ids", abertas.stream().map(ExecucaoAutomatica::id).toList()));
        }
        return abertas;
    }

    @Override
    public boolean jogoJaCoberto(UUID clubeId, UUID partidaId, UUID outraQue) {
        Integer n = jdbc.queryForObject(
                "SELECT count(*) FROM relatorio_automatico WHERE clube_id = :clube AND partida_id = :partida"
                        + " AND marco_min = 0 AND situacao <> 'DESCARTADA' AND id <> :outra",
                new MapSqlParameterSource()
                        .addValue("clube", clubeId)
                        .addValue("partida", partidaId)
                        .addValue("outra", outraQue),
                Integer.class);
        return n != null && n > 0;
    }

    @Override
    public List<UUID> clubesComAbertas() {
        return jdbc.getJdbcTemplate()
                .queryForList("SELECT * FROM relatorio_automatico_clubes_com_abertas()", UUID.class);
    }

    @Override
    public void atualizar(ExecucaoAutomatica e, Instant agora) {
        jdbc.update(
                "UPDATE relatorio_automatico SET partida_id = :partida, situacao = :situacao,"
                        + " coletas = CAST(:coletas AS uuid[]), coleta_iniciada_em = :coletaEm, relatorio_id = :relatorio,"
                        + " tentativas = :tentativas, ultimo_erro = :erro, proxima_tentativa_em = :proxima,"
                        + " avisou_sem_jogo = :avisou, travada_ate = NULL, atualizada_em = :agora"
                        + " WHERE clube_id = :clube AND id = :id",
                new MapSqlParameterSource()
                        .addValue("clube", e.clubeId())
                        .addValue("id", e.id())
                        .addValue("partida", e.partidaId())
                        .addValue("situacao", e.situacao().name())
                        .addValue(
                                "coletas",
                                e.coletas().stream().map(UUID::toString).collect(Collectors.joining(",", "{", "}")))
                        .addValue("coletaEm", tempo(e.coletaIniciadaEm()))
                        .addValue("relatorio", e.relatorioId())
                        .addValue("tentativas", e.tentativas())
                        .addValue("erro", e.ultimoErro())
                        .addValue("proxima", tempo(e.proximaTentativaEm()))
                        .addValue("avisou", e.avisouSemJogo())
                        .addValue("agora", Timestamp.from(agora)));
    }

    @Override
    public List<ExecucaoAutomatica> doJogo(UUID clubeId, UUID partidaId) {
        return jdbc.query(
                "SELECT " + COLUNAS + " FROM relatorio_automatico WHERE clube_id = :clube AND partida_id = :partida"
                        + " ORDER BY criada_em DESC, marco_min",
                new MapSqlParameterSource().addValue("clube", clubeId).addValue("partida", partidaId),
                ExecucoesAutomaticasJdbc::execucao);
    }

    private static Timestamp tempo(Instant i) {
        return i == null ? null : Timestamp.from(i);
    }

    private static Instant instante(ResultSet rs, String coluna) throws SQLException {
        Timestamp t = rs.getTimestamp(coluna);
        return t == null ? null : t.toInstant();
    }

    private static ExecucaoAutomatica execucao(ResultSet rs, int linha) throws SQLException {
        int marco = rs.getInt("marco_min");
        Array coletas = rs.getArray("coletas");
        List<UUID> ids = coletas == null
                ? List.of()
                : Arrays.stream((Object[]) coletas.getArray())
                        .map(o -> o instanceof UUID u ? u : UUID.fromString(o.toString()))
                        .toList();
        return new ExecucaoAutomatica(
                rs.getObject("id", UUID.class),
                rs.getObject("clube_id", UUID.class),
                rs.getObject("partida_encerrada_id", UUID.class),
                rs.getObject("partida_id", UUID.class),
                marco == 0 ? null : Duration.ofMinutes(marco),
                SituacaoDaExecucao.valueOf(rs.getString("situacao")),
                ids,
                instante(rs, "coleta_iniciada_em"),
                rs.getObject("relatorio_id", UUID.class),
                rs.getInt("tentativas"),
                rs.getString("ultimo_erro"),
                instante(rs, "proxima_tentativa_em"),
                rs.getBoolean("avisou_sem_jogo"),
                instante(rs, "criada_em"));
    }
}
