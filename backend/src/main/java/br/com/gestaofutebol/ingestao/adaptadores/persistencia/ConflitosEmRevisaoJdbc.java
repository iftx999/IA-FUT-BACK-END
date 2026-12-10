package br.com.gestaofutebol.ingestao.adaptadores.persistencia;

import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.ingestao.dominio.ConflitoDeFontes;
import br.com.gestaofutebol.ingestao.dominio.ConflitoEmRevisao;
import br.com.gestaofutebol.ingestao.dominio.ConflitosEmRevisao;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Repository
class ConflitosEmRevisaoJdbc implements ConflitosEmRevisao {

    private static final TypeReference<List<ConflitoDeFontes.Valor>> VALORES = new TypeReference<>() {};
    private static final String COLUNAS = "id, partida_id, partida, dado, valores::text AS valores, situacao,"
            + " ocorrido_em, valor_escolhido, resolvido_em";

    private final NamedParameterJdbcTemplate jdbc;
    private final JsonMapper json;

    ConflitosEmRevisaoJdbc(NamedParameterJdbcTemplate jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public boolean registrar(ConflitoDeFontes c) {
        String valores = json.writeValueAsString(c.valores());
        // Mesma partida, dado e valores = mesma divergência, mesmo vindo em outro evento.
        String chave = sha256(c.partidaId() + "|" + c.dado() + "|" + valores);
        int linhas = jdbc.update(
                "INSERT INTO conflito_em_revisao (id, clube_id, evento_id, partida_id, partida, dado, valores, chave,"
                        + " situacao, ocorrido_em) VALUES (:id, :clube, :evento, :partida, :descricao, :dado,"
                        + " CAST(:valores AS jsonb), :chave, 'PENDENTE', :ocorrido) ON CONFLICT DO NOTHING",
                new MapSqlParameterSource()
                        .addValue("id", UUID.randomUUID())
                        .addValue("clube", c.clubeId())
                        .addValue("evento", c.eventoId())
                        .addValue("partida", c.partidaId())
                        .addValue("descricao", limitar(c.partida(), 200))
                        .addValue("dado", limitar(c.dado(), 120))
                        .addValue("valores", valores)
                        .addValue("chave", chave)
                        .addValue("ocorrido", Timestamp.from(c.ocorridoEm() == null ? Instant.now() : c.ocorridoEm())));
        return linhas > 0;
    }

    @Override
    public Pagina<ConflitoEmRevisao> pendentes(UUID clubeId, PedidoPagina pedido) {
        var p = new MapSqlParameterSource()
                .addValue("clube", clubeId)
                .addValue("limite", pedido.tamanho())
                .addValue("inicio", (long) pedido.pagina() * pedido.tamanho());
        String filtro = " FROM conflito_em_revisao WHERE clube_id = :clube AND situacao = 'PENDENTE'";
        Long total = jdbc.queryForObject("SELECT count(*)" + filtro, p, Long.class);
        List<ConflitoEmRevisao> itens = jdbc.query(
                "SELECT " + COLUNAS + filtro + " ORDER BY ocorrido_em, id LIMIT :limite OFFSET :inicio",
                p,
                this::mapear);
        return new Pagina<>(itens, pedido.pagina(), pedido.tamanho(), total == null ? 0 : total);
    }

    @Override
    public Optional<ConflitoEmRevisao> porId(UUID clubeId, UUID id) {
        return jdbc
                .query(
                        "SELECT " + COLUNAS + " FROM conflito_em_revisao WHERE clube_id = :clube AND id = :id",
                        new MapSqlParameterSource().addValue("clube", clubeId).addValue("id", id),
                        this::mapear)
                .stream()
                .findFirst();
    }

    @Override
    public void resolver(UUID clubeId, UUID id, String valorEscolhido, UUID usuarioId, Instant agora) {
        jdbc.update(
                "UPDATE conflito_em_revisao SET situacao = 'RESOLVIDO', valor_escolhido = :escolhido,"
                        + " resolvido_em = :agora, resolvido_por = :usuario WHERE clube_id = :clube AND id = :id"
                        + " AND situacao = 'PENDENTE'",
                new MapSqlParameterSource()
                        .addValue("clube", clubeId)
                        .addValue("id", id)
                        .addValue("escolhido", limitar(valorEscolhido, 200))
                        .addValue("usuario", usuarioId)
                        .addValue("agora", Timestamp.from(agora)));
    }

    private ConflitoEmRevisao mapear(ResultSet rs, int i) throws SQLException {
        Timestamp resolvido = rs.getTimestamp("resolvido_em");
        return new ConflitoEmRevisao(
                rs.getObject("id", UUID.class),
                rs.getObject("partida_id", UUID.class),
                rs.getString("partida"),
                rs.getString("dado"),
                json.readValue(rs.getString("valores"), VALORES),
                ConflitoEmRevisao.Situacao.valueOf(rs.getString("situacao")),
                rs.getTimestamp("ocorrido_em").toInstant(),
                rs.getString("valor_escolhido"),
                resolvido == null ? null : resolvido.toInstant());
    }

    private static String limitar(String texto, int maximo) {
        return texto == null || texto.length() <= maximo ? texto : texto.substring(0, maximo);
    }

    private static String sha256(String texto) {
        try {
            return HexFormat.of()
                    .formatHex(MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
