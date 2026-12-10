package br.com.gestaofutebol.ingestao.adaptadores.persistencia;

import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.ingestao.dominio.ColetaBruta;
import br.com.gestaofutebol.ingestao.dominio.ColetasBrutas;
import br.com.gestaofutebol.ingestao.dominio.DadoBruto;
import br.com.gestaofutebol.ingestao.dominio.EstatisticasDaFonte;
import br.com.gestaofutebol.ingestao.dominio.JanelaDeColeta;
import br.com.gestaofutebol.ingestao.dominio.StatusDaColeta;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class ColetasBrutasJdbc implements ColetasBrutas {

    private static final String COLUNAS = "id, clube_id, fonte_id, partida_id, antecedencia_min, status, tentativas,"
            + " iniciada_em, concluida_em, tipo_conteudo, url_origem, hash_sha256, erro, reexecucao_de";

    private final NamedParameterJdbcTemplate jdbc;

    ColetasBrutasJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<UUID> reservar(UUID clubeId, UUID fonteId, JanelaDeColeta janela, Instant agora) {
        return jdbc
                .queryForList(
                        "INSERT INTO coleta_bruta (id, clube_id, fonte_id, partida_id, antecedencia_min, status,"
                                + " iniciada_em) VALUES (:id, :clube, :fonte, :partida, :antecedencia, 'EM_ANDAMENTO',"
                                + " :agora) ON CONFLICT (fonte_id, partida_id, antecedencia_min) WHERE reexecucao_de IS NULL"
                                + " DO NOTHING RETURNING id",
                        new MapSqlParameterSource()
                                .addValue("id", UUID.randomUUID())
                                .addValue("clube", clubeId)
                                .addValue("fonte", fonteId)
                                .addValue("partida", janela.partida().id())
                                .addValue("antecedencia", janela.antecedencia().toMinutes())
                                .addValue("agora", Timestamp.from(agora)),
                        UUID.class)
                .stream()
                .findFirst();
    }

    @Override
    public void concluir(UUID coletaId, DadoBruto dado, int tentativas, Instant agora) {
        byte[] conteudo = dado.conteudo();
        jdbc.update(
                "UPDATE coleta_bruta SET status = 'CONCLUIDA', tentativas = :tentativas, concluida_em = :agora,"
                        + " conteudo = :conteudo, tamanho_bytes = :tamanho, tipo_conteudo = :tipo, url_origem = :url,"
                        + " hash_sha256 = :hash"
                        + " WHERE id = :id",
                new MapSqlParameterSource()
                        .addValue("id", coletaId)
                        .addValue("tentativas", tentativas)
                        .addValue("agora", Timestamp.from(agora))
                        .addValue("conteudo", conteudo)
                        .addValue("tamanho", conteudo.length)
                        .addValue("tipo", limitar(dado.tipoDeConteudo(), 120))
                        .addValue("url", limitar(dado.urlDeOrigem(), 1000))
                        .addValue("hash", sha256(conteudo)));
    }

    @Override
    public void falhar(UUID coletaId, String erro, int tentativas, Instant agora) {
        jdbc.update(
                "UPDATE coleta_bruta SET status = 'FALHOU', tentativas = :tentativas, concluida_em = :agora,"
                        + " erro = :erro WHERE id = :id",
                new MapSqlParameterSource()
                        .addValue("id", coletaId)
                        .addValue("tentativas", tentativas)
                        .addValue("agora", Timestamp.from(agora))
                        .addValue("erro", limitar(erro, 300)));
    }

    @Override
    public Optional<ColetaBruta> porId(UUID clubeId, UUID coletaId) {
        return jdbc
                .query(
                        "SELECT " + COLUNAS + " FROM coleta_bruta WHERE clube_id = :clube AND id = :id",
                        Map.of("clube", clubeId, "id", coletaId),
                        (rs, i) -> mapear(rs))
                .stream()
                .findFirst();
    }

    @Override
    public Optional<byte[]> conteudo(UUID clubeId, UUID coletaId) {
        return jdbc
                .query(
                        "SELECT conteudo FROM coleta_bruta WHERE clube_id = :clube AND id = :id AND conteudo IS NOT NULL",
                        Map.of("clube", clubeId, "id", coletaId),
                        (rs, i) -> rs.getBytes("conteudo"))
                .stream()
                .findFirst();
    }

    @Override
    public List<ColetaBruta> comEventoPendente(UUID clubeId, Instant antesDe) {
        return jdbc.query(
                "SELECT " + COLUNAS + " FROM coleta_bruta WHERE clube_id = :clube AND evento_publicado_em IS NULL"
                        + " AND status <> 'EM_ANDAMENTO' AND concluida_em < :antes ORDER BY concluida_em LIMIT 500",
                new MapSqlParameterSource().addValue("clube", clubeId).addValue("antes", Timestamp.from(antesDe)),
                (rs, i) -> mapear(rs));
    }

    @Override
    public void marcarEventoPublicado(UUID coletaId, Instant agora) {
        jdbc.update(
                "UPDATE coleta_bruta SET evento_publicado_em = :agora WHERE id = :id",
                new MapSqlParameterSource().addValue("id", coletaId).addValue("agora", Timestamp.from(agora)));
    }

    @Override
    public List<ColetaBruta> falhasSeguidas(UUID clubeId, UUID fonteId) {
        return jdbc.query(
                "SELECT " + COLUNAS + " FROM coleta_bruta WHERE clube_id = :clube AND fonte_id = :fonte"
                        + " AND status = 'FALHOU' AND concluida_em > COALESCE((SELECT max(concluida_em) FROM"
                        + " coleta_bruta WHERE clube_id = :clube AND fonte_id = :fonte AND status = 'CONCLUIDA'),"
                        + " '-infinity') ORDER BY concluida_em, id LIMIT 1000",
                new MapSqlParameterSource().addValue("clube", clubeId).addValue("fonte", fonteId),
                (rs, i) -> mapear(rs));
    }

    @Override
    public Pagina<ColetaBruta> listar(UUID clubeId, UUID fonteId, PedidoPagina pedido) {
        var parametros = new MapSqlParameterSource()
                .addValue("clube", clubeId)
                .addValue("fonte", fonteId)
                .addValue("limite", pedido.tamanho())
                .addValue("inicio", (long) pedido.pagina() * pedido.tamanho());
        String filtro =
                " FROM coleta_bruta WHERE clube_id = :clube" + (fonteId == null ? "" : " AND fonte_id = :fonte");
        Long total = jdbc.queryForObject("SELECT count(*)" + filtro, parametros, Long.class);
        List<ColetaBruta> itens = jdbc.query(
                "SELECT " + COLUNAS + filtro + " ORDER BY iniciada_em DESC, id LIMIT :limite OFFSET :inicio",
                parametros,
                (rs, i) -> mapear(rs));
        return new Pagina<>(itens, pedido.pagina(), pedido.tamanho(), total == null ? 0 : total);
    }

    @Override
    public UUID reservarReexecucao(ColetaBruta original, Instant agora) {
        UUID id = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO coleta_bruta (id, clube_id, fonte_id, partida_id, antecedencia_min, status, iniciada_em,"
                        + " reexecucao_de) VALUES (:id, :clube, :fonte, :partida, :antecedencia, 'EM_ANDAMENTO', :agora,"
                        + " :original)",
                new MapSqlParameterSource()
                        .addValue("id", id)
                        .addValue("clube", original.clubeId())
                        .addValue("fonte", original.fonteId())
                        .addValue("partida", original.partidaId())
                        .addValue("antecedencia", original.antecedencia().toMinutes())
                        .addValue("agora", Timestamp.from(agora))
                        .addValue("original", original.id()));
        return id;
    }

    @Override
    public Map<UUID, EstatisticasDaFonte> estatisticas(UUID clubeId, Instant desde) {
        // Uma consulta para todas as fontes; a última terminada vem por DISTINCT ON.
        var parametros =
                new MapSqlParameterSource().addValue("clube", clubeId).addValue("desde", Timestamp.from(desde));
        Map<UUID, EstatisticasDaFonte> porFonte = new HashMap<>();
        jdbc.query(
                "WITH ultima AS (SELECT DISTINCT ON (fonte_id) fonte_id, status, erro, concluida_em FROM coleta_bruta"
                        + " WHERE clube_id = :clube AND status <> 'EM_ANDAMENTO' ORDER BY fonte_id, concluida_em DESC, id)"
                        + " SELECT c.fonte_id, max(c.concluida_em) FILTER (WHERE c.status = 'CONCLUIDA') AS sucesso,"
                        + " u.concluida_em AS terminada, u.status AS status_ultima, u.erro AS erro_ultima,"
                        + " count(*) FILTER (WHERE c.status <> 'EM_ANDAMENTO' AND c.concluida_em >= :desde) AS recentes,"
                        + " count(*) FILTER (WHERE c.status = 'FALHOU' AND c.concluida_em >= :desde) AS falhas,"
                        + " avg(EXTRACT(EPOCH FROM (c.concluida_em - c.iniciada_em)) * 1000) FILTER (WHERE"
                        + " c.status <> 'EM_ANDAMENTO' AND c.concluida_em >= :desde) AS tempo_ms,"
                        + " COALESCE(sum(c.tamanho_bytes) FILTER (WHERE c.concluida_em >= :desde), 0) AS bytes"
                        + " FROM coleta_bruta c LEFT JOIN ultima u ON u.fonte_id = c.fonte_id"
                        + " WHERE c.clube_id = :clube GROUP BY c.fonte_id, u.concluida_em, u.status, u.erro",
                parametros,
                rs -> {
                    Timestamp sucesso = rs.getTimestamp("sucesso");
                    Timestamp terminada = rs.getTimestamp("terminada");
                    Number tempo = (Number) rs.getObject("tempo_ms");
                    boolean falhou = "FALHOU".equals(rs.getString("status_ultima"));
                    porFonte.put(
                            rs.getObject("fonte_id", UUID.class),
                            new EstatisticasDaFonte(
                                    sucesso == null ? null : sucesso.toInstant(),
                                    terminada == null ? null : terminada.toInstant(),
                                    falhou,
                                    falhou ? rs.getString("erro_ultima") : null,
                                    rs.getInt("recentes"),
                                    rs.getInt("falhas"),
                                    tempo == null ? null : Math.round(tempo.doubleValue()),
                                    rs.getLong("bytes")));
                });
        return porFonte;
    }

    private static ColetaBruta mapear(ResultSet rs) throws SQLException {
        Timestamp concluida = rs.getTimestamp("concluida_em");
        return new ColetaBruta(
                rs.getObject("id", UUID.class),
                rs.getObject("clube_id", UUID.class),
                rs.getObject("fonte_id", UUID.class),
                rs.getObject("partida_id", UUID.class),
                Duration.ofMinutes(rs.getInt("antecedencia_min")),
                StatusDaColeta.valueOf(rs.getString("status")),
                rs.getInt("tentativas"),
                rs.getTimestamp("iniciada_em").toInstant(),
                concluida == null ? null : concluida.toInstant(),
                rs.getString("tipo_conteudo"),
                rs.getString("url_origem"),
                rs.getString("hash_sha256"),
                rs.getString("erro"),
                rs.getObject("reexecucao_de", UUID.class));
    }

    private static String limitar(String texto, int maximo) {
        return texto == null || texto.length() <= maximo ? texto : texto.substring(0, maximo);
    }

    private static String sha256(byte[] conteudo) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(conteudo));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
