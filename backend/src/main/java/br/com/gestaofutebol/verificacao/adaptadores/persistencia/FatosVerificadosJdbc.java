package br.com.gestaofutebol.verificacao.adaptadores.persistencia;

import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.ingestao.dominio.TipoDeFonte;
import br.com.gestaofutebol.verificacao.dominio.Afirmacao;
import br.com.gestaofutebol.verificacao.dominio.AssuntoDoFato;
import br.com.gestaofutebol.verificacao.dominio.EventoDoHistorico;
import br.com.gestaofutebol.verificacao.dominio.FatoParaVerificar;
import br.com.gestaofutebol.verificacao.dominio.FatoVerificado;
import br.com.gestaofutebol.verificacao.dominio.FatosVerificados;
import br.com.gestaofutebol.verificacao.dominio.FiltroDeFatos;
import br.com.gestaofutebol.verificacao.dominio.HistoricoDoFato;
import br.com.gestaofutebol.verificacao.dominio.NivelDeConfianca;
import br.com.gestaofutebol.verificacao.dominio.NovoFato;
import br.com.gestaofutebol.verificacao.dominio.OrigemDoFato;
import br.com.gestaofutebol.verificacao.dominio.SituacaoDoFato;
import br.com.gestaofutebol.verificacao.dominio.TipoDeFato;
import br.com.gestaofutebol.verificacao.dominio.VerificacaoCruzada;
import java.math.BigDecimal;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Repository
class FatosVerificadosJdbc implements FatosVerificados {

    private static final TypeReference<LinkedHashMap<String, String>> TIPO_DO_VALOR = new TypeReference<>() {};

    /** Nomes dos times na ordem do array, sem N+1. */
    private static final String SELECT = "SELECT f.id, f.tipo, f.chave_externa, f.valor::text AS valor, f.descricao,"
            + " f.confianca, f.fonte_id, d.nome AS fonte, d.tipo AS tipo_fonte, f.coleta_id, f.url, f.coletado_em,"
            + " f.partida_id, f.entidade_id, f.times, ARRAY(SELECT t.nome FROM unnest(f.times) WITH ORDINALITY"
            + " AS u(id, n) JOIN time_futebol t ON t.id = u.id ORDER BY u.n) AS nomes_dos_times, f.registrado_em,"
            + " f.atualizado_em, f.situacao, f.fontes_independentes, f.peso_fonte, f.reavaliar"
            + " FROM fato_verificado f JOIN fonte_dados d ON d.id = f.fonte_id";

    private final NamedParameterJdbcTemplate jdbc;
    private final JsonMapper json;

    FatosVerificadosJdbc(NamedParameterJdbcTemplate jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public Registro registrar(
            UUID clubeId,
            UUID fonteId,
            UUID coletaId,
            String url,
            Instant coletadoEm,
            NivelDeConfianca confianca,
            NovoFato fato,
            AssuntoDoFato assunto,
            boolean especulado,
            Instant referenciaEm,
            BigDecimal peso,
            Instant agora) {
        var p = new MapSqlParameterSource()
                .addValue("id", UUID.randomUUID())
                .addValue("clube", clubeId)
                .addValue("tipo", fato.tipo().name())
                .addValue("chave", fato.chaveExterna())
                .addValue("valor", json.writeValueAsString(fato.valor()))
                .addValue("descricao", fato.descricao())
                .addValue("confianca", confianca.name())
                .addValue("fonte", fonteId)
                .addValue("coleta", coletaId)
                .addValue("url", url)
                .addValue("coletado", Timestamp.from(coletadoEm))
                .addValue("partida", fato.partidaId())
                .addValue("entidade", fato.entidadeId())
                .addValue(
                        "times",
                        "{"
                                + String.join(
                                        ",",
                                        fato.times().stream()
                                                .map(UUID::toString)
                                                .toList()) + "}")
                .addValue("assunto", assunto == null ? null : assunto.assunto())
                .addValue("sentido", assunto == null ? null : assunto.sentido())
                .addValue("especulado", especulado)
                .addValue("referencia", Timestamp.from(referenciaEm))
                .addValue("peso", peso)
                .addValue("agora", Timestamp.from(agora));
        // Coleta mais nova (ou a mesma) manda no valor; a entidade ligada nunca se perde. A confiança de
        // fato que já existe é da verificação cruzada. O CTE vê o estado de antes do upsert.
        String novaColeta = "f.coletado_em <= EXCLUDED.coletado_em";
        Registro registro = jdbc.queryForObject(
                "WITH antigo AS (SELECT id, valor, assunto FROM fato_verificado WHERE fonte_id = :fonte"
                        + " AND tipo = :tipo AND chave_externa = :chave)"
                        + " INSERT INTO fato_verificado AS f (id, clube_id, tipo, chave_externa, valor, descricao,"
                        + " confianca, fonte_id, coleta_id, url, coletado_em, partida_id, entidade_id, times,"
                        + " registrado_em, atualizado_em, assunto, sentido, especulado, referencia_em, peso_fonte)"
                        + " VALUES (:id, :clube, :tipo, :chave, CAST(:valor AS jsonb), :descricao, :confianca,"
                        + " :fonte, :coleta, :url, :coletado, :partida, :entidade, CAST(:times AS uuid[]), :agora,"
                        + " :agora, :assunto, :sentido, :especulado, :referencia, :peso)"
                        + " ON CONFLICT (fonte_id, tipo, chave_externa) DO UPDATE SET"
                        + " valor = CASE WHEN " + novaColeta + " THEN EXCLUDED.valor ELSE f.valor END,"
                        + " descricao = CASE WHEN " + novaColeta + " THEN EXCLUDED.descricao ELSE f.descricao END,"
                        + " coleta_id = CASE WHEN " + novaColeta + " THEN EXCLUDED.coleta_id ELSE f.coleta_id END,"
                        + " url = CASE WHEN " + novaColeta + " THEN EXCLUDED.url ELSE f.url END,"
                        + " times = CASE WHEN " + novaColeta + " THEN EXCLUDED.times ELSE f.times END,"
                        + " assunto = CASE WHEN " + novaColeta + " THEN EXCLUDED.assunto ELSE f.assunto END,"
                        + " sentido = CASE WHEN " + novaColeta + " THEN EXCLUDED.sentido ELSE f.sentido END,"
                        + " especulado = CASE WHEN " + novaColeta + " THEN EXCLUDED.especulado ELSE f.especulado END,"
                        + " referencia_em = CASE WHEN " + novaColeta + " THEN EXCLUDED.referencia_em"
                        + " ELSE f.referencia_em END,"
                        + " partida_id = COALESCE(EXCLUDED.partida_id, f.partida_id),"
                        + " entidade_id = COALESCE(EXCLUDED.entidade_id, f.entidade_id),"
                        + " atualizado_em = CASE WHEN " + novaColeta + " AND f.valor IS DISTINCT FROM EXCLUDED.valor"
                        + " THEN EXCLUDED.atualizado_em ELSE f.atualizado_em END,"
                        + " coletado_em = GREATEST(f.coletado_em, EXCLUDED.coletado_em)"
                        + " RETURNING f.id, (SELECT a.id FROM antigo a) IS NULL AS novo,"
                        + " (SELECT a.valor FROM antigo a) IS DISTINCT FROM f.valor AS valor_alterado,"
                        + " (SELECT a.assunto FROM antigo a) AS assunto_antigo",
                p,
                (rs, i) -> {
                    boolean novo = rs.getBoolean("novo");
                    return new Registro(
                            rs.getObject("id", UUID.class),
                            novo,
                            !novo && rs.getBoolean("valor_alterado"),
                            rs.getString("assunto_antigo"));
                });
        jdbc.update(
                "INSERT INTO fato_coleta (fato_id, coleta_id, clube_id) VALUES (:fato, :coleta, :clube)"
                        + " ON CONFLICT DO NOTHING",
                new MapSqlParameterSource()
                        .addValue("fato", registro.id())
                        .addValue("coleta", coletaId)
                        .addValue("clube", clubeId));
        return registro;
    }

    @Override
    public List<String> assuntosDe(UUID clubeId, Collection<UUID> fatos) {
        if (fatos.isEmpty()) {
            return List.of();
        }
        return jdbc.queryForList(
                "SELECT DISTINCT assunto FROM fato_verificado WHERE clube_id = :clube AND id IN (:fatos)"
                        + " AND assunto IS NOT NULL ORDER BY assunto",
                new MapSqlParameterSource().addValue("clube", clubeId).addValue("fatos", fatos),
                String.class);
    }

    @Override
    public List<String> assuntosDaFonte(UUID clubeId, UUID fonteId) {
        return jdbc.queryForList(
                "SELECT DISTINCT assunto FROM fato_verificado WHERE clube_id = :clube AND fonte_id = :fonte"
                        + " AND assunto IS NOT NULL ORDER BY assunto",
                new MapSqlParameterSource().addValue("clube", clubeId).addValue("fonte", fonteId),
                String.class);
    }

    @Override
    public List<FatoParaVerificar> doAssunto(UUID clubeId, String assunto) {
        return jdbc.query(
                "SELECT f.id, f.fonte_id, d.nome AS fonte, d.tipo AS tipo_fonte, d.ativa, d.peso_confianca,"
                        + " d.url AS url_fonte, f.url, f.valor::text AS valor, f.sentido, f.especulado,"
                        + " f.referencia_em, f.confianca, f.situacao, f.substituido_por, f.fontes_independentes,"
                        + " f.peso_fonte FROM fato_verificado f JOIN fonte_dados d ON d.id = f.fonte_id"
                        + " WHERE f.clube_id = :clube AND f.assunto = :assunto ORDER BY f.referencia_em, f.id",
                new MapSqlParameterSource().addValue("clube", clubeId).addValue("assunto", assunto),
                (rs, i) -> {
                    Map<String, String> valor = json.readValue(rs.getString("valor"), TIPO_DO_VALOR);
                    String dominio = Afirmacao.dominioDe(rs.getString("url"));
                    var afirmacao = new Afirmacao(
                            rs.getObject("id", UUID.class),
                            rs.getObject("fonte_id", UUID.class),
                            TipoDeFonte.valueOf(rs.getString("tipo_fonte")),
                            rs.getBoolean("ativa"),
                            rs.getBigDecimal("peso_confianca"),
                            dominio != null ? dominio : Afirmacao.dominioDe(rs.getString("url_fonte")),
                            AssuntoDoFato.normalizar(valor.get("trecho")),
                            AssuntoDoFato.normalizar(valor.get("titulo")),
                            rs.getString("sentido"),
                            rs.getBoolean("especulado"),
                            rs.getTimestamp("referencia_em").toInstant());
                    return new FatoParaVerificar(
                            afirmacao,
                            rs.getString("fonte"),
                            valor,
                            NivelDeConfianca.valueOf(rs.getString("confianca")),
                            SituacaoDoFato.valueOf(rs.getString("situacao")),
                            rs.getObject("substituido_por", UUID.class),
                            rs.getInt("fontes_independentes"),
                            rs.getBigDecimal("peso_fonte"));
                });
    }

    @Override
    public void aplicar(
            UUID clubeId, UUID fatoId, VerificacaoCruzada.Avaliacao avaliacao, BigDecimal peso, Instant agora) {
        jdbc.update(
                "UPDATE fato_verificado SET atualizado_em = CASE WHEN confianca <> :confianca"
                        + " OR situacao <> :situacao THEN :agora ELSE atualizado_em END, confianca = :confianca,"
                        + " situacao = :situacao, substituido_por = :por, fontes_independentes = :fontes,"
                        + " peso_fonte = :peso WHERE clube_id = :clube AND id = :id",
                new MapSqlParameterSource()
                        .addValue("confianca", avaliacao.confianca().name())
                        .addValue("situacao", avaliacao.situacao().name())
                        .addValue("por", avaliacao.substituidoPor())
                        .addValue("fontes", avaliacao.fontesIndependentes())
                        .addValue("peso", peso)
                        .addValue("agora", Timestamp.from(agora))
                        .addValue("clube", clubeId)
                        .addValue("id", fatoId));
    }

    @Override
    public List<UUID> marcarReavaliacao(UUID clubeId, UUID fonteId, boolean reavaliar) {
        return jdbc.queryForList(
                "UPDATE fato_verificado SET reavaliar = :reavaliar WHERE clube_id = :clube AND fonte_id = :fonte"
                        + " AND reavaliar <> :reavaliar RETURNING id",
                new MapSqlParameterSource()
                        .addValue("reavaliar", reavaliar)
                        .addValue("clube", clubeId)
                        .addValue("fonte", fonteId),
                UUID.class);
    }

    @Override
    public void registrarHistorico(UUID clubeId, HistoricoDoFato h) {
        jdbc.update(
                "INSERT INTO fato_historico (id, clube_id, fato_id, ocorrido_em, evento, confianca, situacao,"
                        + " detalhe) SELECT :id, :clube, :fato, :quando, :evento, :confianca,"
                        + " COALESCE(:situacao, f.situacao), :detalhe FROM fato_verificado f"
                        + " WHERE f.clube_id = :clube AND f.id = :fato",
                new MapSqlParameterSource()
                        .addValue("id", UUID.randomUUID())
                        .addValue("clube", clubeId)
                        .addValue("fato", h.fatoId())
                        .addValue("quando", Timestamp.from(h.ocorridoEm()))
                        .addValue("evento", h.evento().name())
                        .addValue("confianca", h.confianca().name())
                        .addValue(
                                "situacao",
                                h.situacao() == null ? null : h.situacao().name())
                        .addValue("detalhe", h.detalhe()));
    }

    @Override
    public List<HistoricoDoFato> historico(UUID clubeId, UUID fatoId) {
        return jdbc.query(
                "SELECT * FROM fato_historico WHERE clube_id = :clube AND fato_id = :fato"
                        + " ORDER BY ocorrido_em, id LIMIT 200",
                new MapSqlParameterSource().addValue("clube", clubeId).addValue("fato", fatoId),
                (rs, i) -> new HistoricoDoFato(
                        rs.getObject("fato_id", UUID.class),
                        rs.getTimestamp("ocorrido_em").toInstant(),
                        EventoDoHistorico.valueOf(rs.getString("evento")),
                        NivelDeConfianca.valueOf(rs.getString("confianca")),
                        SituacaoDoFato.valueOf(rs.getString("situacao")),
                        rs.getString("detalhe")));
    }

    @Override
    public List<FatoVerificado> relacionados(UUID clubeId, UUID fatoId) {
        return jdbc.query(
                SELECT + " WHERE f.clube_id = :clube AND f.id <> :id AND f.assunto = (SELECT o.assunto FROM"
                        + " fato_verificado o WHERE o.clube_id = :clube AND o.id = :id)"
                        + " ORDER BY f.referencia_em DESC, f.id LIMIT 50",
                new MapSqlParameterSource().addValue("clube", clubeId).addValue("id", fatoId),
                this::fato);
    }

    @Override
    public Pagina<FatoVerificado> buscar(UUID clubeId, FiltroDeFatos filtro, PedidoPagina pedido) {
        var p = new MapSqlParameterSource()
                .addValue("clube", clubeId)
                .addValue("limite", pedido.tamanho())
                .addValue("inicio", (long) pedido.pagina() * pedido.tamanho());
        var onde = new StringBuilder(" WHERE f.clube_id = :clube");
        if (filtro.tipo() != null) {
            onde.append(" AND f.tipo = :tipo");
            p.addValue("tipo", filtro.tipo().name());
        }
        if (filtro.confianca() != null) {
            onde.append(" AND f.confianca = :confianca");
            p.addValue("confianca", filtro.confianca().name());
        }
        if (filtro.situacao() != null) {
            onde.append(" AND f.situacao = :situacao");
            p.addValue("situacao", filtro.situacao().name());
        }
        if (filtro.timeId() != null) {
            onde.append(" AND f.times @> ARRAY[CAST(:time AS uuid)]");
            p.addValue("time", filtro.timeId());
        }
        if (filtro.de() != null) {
            onde.append(" AND f.coletado_em >= :de");
            p.addValue("de", Timestamp.from(filtro.de()));
        }
        if (filtro.ate() != null) {
            onde.append(" AND f.coletado_em < :ate");
            p.addValue("ate", Timestamp.from(filtro.ate()));
        }
        Long total = jdbc.queryForObject("SELECT count(*) FROM fato_verificado f" + onde, p, Long.class);
        List<FatoVerificado> itens = jdbc.query(
                SELECT + onde + " ORDER BY f.coletado_em DESC, f.id LIMIT :limite OFFSET :inicio", p, this::fato);
        return new Pagina<>(itens, pedido.pagina(), pedido.tamanho(), total == null ? 0 : total);
    }

    @Override
    public Optional<FatoVerificado> porId(UUID clubeId, UUID id) {
        return jdbc
                .query(
                        SELECT + " WHERE f.clube_id = :clube AND f.id = :id",
                        new MapSqlParameterSource().addValue("clube", clubeId).addValue("id", id),
                        this::fato)
                .stream()
                .findFirst();
    }

    @Override
    public List<UUID> coletasDe(UUID clubeId, UUID fatoId) {
        return jdbc.queryForList(
                "SELECT fc.coleta_id FROM fato_coleta fc JOIN coleta_bruta c ON c.id = fc.coleta_id"
                        + " WHERE fc.clube_id = :clube AND fc.fato_id = :fato ORDER BY c.iniciada_em DESC LIMIT 50",
                new MapSqlParameterSource().addValue("clube", clubeId).addValue("fato", fatoId),
                UUID.class);
    }

    @Override
    public List<FatoVerificado> porIds(UUID clubeId, Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return jdbc.query(
                SELECT + " WHERE f.clube_id = :clube AND f.id IN (:ids)",
                new MapSqlParameterSource().addValue("clube", clubeId).addValue("ids", ids),
                this::fato);
    }

    @Override
    public List<FatoVerificado> porEntidades(UUID clubeId, Collection<UUID> entidades) {
        if (entidades.isEmpty()) {
            return List.of();
        }
        return jdbc.query(
                SELECT + " WHERE f.clube_id = :clube AND f.entidade_id IN (:entidades) ORDER BY f.coletado_em DESC",
                new MapSqlParameterSource().addValue("clube", clubeId).addValue("entidades", entidades),
                this::fato);
    }

    @Override
    public List<FatoVerificado> dasPartidas(UUID clubeId, Collection<UUID> partidas, Collection<TipoDeFato> tipos) {
        if (partidas.isEmpty() || tipos.isEmpty()) {
            return List.of();
        }
        return jdbc.query(
                SELECT + " WHERE f.clube_id = :clube AND f.partida_id IN (:partidas) AND f.tipo IN (:tipos)"
                        + " ORDER BY f.coletado_em DESC, f.id",
                new MapSqlParameterSource()
                        .addValue("clube", clubeId)
                        .addValue("partidas", partidas)
                        .addValue("tipos", tipos.stream().map(Enum::name).toList()),
                this::fato);
    }

    @Override
    public List<FatoVerificado> doTime(UUID clubeId, UUID timeId, Collection<TipoDeFato> tipos) {
        if (tipos.isEmpty()) {
            return List.of();
        }
        return jdbc.query(
                SELECT
                        + " WHERE f.clube_id = :clube AND f.times @> ARRAY[CAST(:time AS uuid)] AND f.tipo IN (:tipos)"
                        + " ORDER BY f.coletado_em DESC, f.id",
                new MapSqlParameterSource()
                        .addValue("clube", clubeId)
                        .addValue("time", timeId)
                        .addValue("tipos", tipos.stream().map(Enum::name).toList()),
                this::fato);
    }

    private FatoVerificado fato(ResultSet rs, int i) throws SQLException {
        return new FatoVerificado(
                rs.getObject("id", UUID.class),
                TipoDeFato.valueOf(rs.getString("tipo")),
                rs.getString("chave_externa"),
                json.readValue(rs.getString("valor"), TIPO_DO_VALOR),
                rs.getString("descricao"),
                NivelDeConfianca.valueOf(rs.getString("confianca")),
                new OrigemDoFato(
                        rs.getObject("fonte_id", UUID.class),
                        rs.getString("fonte"),
                        TipoDeFonte.valueOf(rs.getString("tipo_fonte")),
                        rs.getObject("coleta_id", UUID.class),
                        rs.getString("url"),
                        rs.getTimestamp("coletado_em").toInstant()),
                rs.getObject("partida_id", UUID.class),
                rs.getObject("entidade_id", UUID.class),
                lista(rs.getArray("times"), UUID.class),
                lista(rs.getArray("nomes_dos_times"), String.class),
                rs.getTimestamp("registrado_em").toInstant(),
                rs.getTimestamp("atualizado_em").toInstant(),
                SituacaoDoFato.valueOf(rs.getString("situacao")),
                rs.getInt("fontes_independentes"),
                rs.getBigDecimal("peso_fonte"),
                rs.getBoolean("reavaliar"));
    }

    private static <T> List<T> lista(Array array, Class<T> tipo) throws SQLException {
        if (array == null) {
            return List.of();
        }
        Object[] itens = (Object[]) array.getArray();
        return Arrays.stream(itens).map(tipo::cast).toList();
    }
}
