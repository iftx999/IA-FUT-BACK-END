package br.com.gestaofutebol.extracao.adaptadores.persistencia;

import br.com.gestaofutebol.extracao.dominio.ItemDeTexto;
import br.com.gestaofutebol.extracao.dominio.TextoColetado;
import br.com.gestaofutebol.extracao.dominio.TextosColetados;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class TextosColetadosJdbc implements TextosColetados {

    private static final int TAMANHO_MAXIMO_ERRO = 300;

    private final NamedParameterJdbcTemplate jdbc;

    TextosColetadosJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public int guardarNovos(UUID clubeId, UUID fonteId, UUID coletaId, List<ItemDeTexto> itens, Instant agora) {
        int novos = 0;
        for (ItemDeTexto item : itens) {
            novos += jdbc.update(
                    "INSERT INTO texto_coletado (id, clube_id, fonte_id, coleta_id, chave, url, titulo, texto,"
                            + " publicado_em, situacao, criado_em) VALUES (:id, :clube, :fonte, :coleta, :chave,"
                            + " :url, :titulo, :texto, :publicado, 'PENDENTE', :agora)"
                            + " ON CONFLICT (fonte_id, chave) DO NOTHING",
                    new MapSqlParameterSource()
                            .addValue("id", UUID.randomUUID())
                            .addValue("clube", clubeId)
                            .addValue("fonte", fonteId)
                            .addValue("coleta", coletaId)
                            .addValue("chave", item.chave())
                            .addValue("url", item.url() != null && item.url().length() <= 500 ? item.url() : null)
                            .addValue("titulo", item.titulo())
                            .addValue("texto", item.texto())
                            .addValue("publicado", ts(item.publicadoEm()))
                            .addValue("agora", ts(agora)));
        }
        return novos;
    }

    @Override
    public List<TextoColetado> pendentes(UUID clubeId, int limite) {
        return jdbc.query(
                "SELECT * FROM texto_coletado WHERE clube_id = :clube AND situacao = 'PENDENTE'"
                        + " ORDER BY criado_em, id LIMIT :limite",
                Map.of("clube", clubeId, "limite", limite),
                (rs, i) -> texto(rs));
    }

    @Override
    public void concluir(UUID clubeId, UUID id, int fatos, String modelo, String versaoPrompt, Instant agora) {
        jdbc.update(
                "UPDATE texto_coletado SET situacao = :situacao, fatos = :fatos, modelo = :modelo,"
                        + " versao_prompt = :versao, texto = NULL, erro = NULL, processado_em = :agora,"
                        + " tentativas = tentativas + 1 WHERE clube_id = :clube AND id = :id",
                new MapSqlParameterSource()
                        .addValue("situacao", fatos > 0 ? "EXTRAIDO" : "SEM_FATO")
                        .addValue("fatos", fatos)
                        .addValue("modelo", modelo)
                        .addValue("versao", versaoPrompt)
                        .addValue("agora", ts(agora))
                        .addValue("clube", clubeId)
                        .addValue("id", id));
    }

    @Override
    public void adiar(UUID clubeId, UUID id, String erro) {
        jdbc.update(
                "UPDATE texto_coletado SET tentativas = tentativas + 1, erro = :erro"
                        + " WHERE clube_id = :clube AND id = :id",
                Map.of("erro", cortar(erro), "clube", clubeId, "id", id));
    }

    @Override
    public void falhar(UUID clubeId, UUID id, String erro, Instant agora) {
        jdbc.update(
                "UPDATE texto_coletado SET situacao = 'FALHOU', texto = NULL, erro = :erro,"
                        + " processado_em = :agora, tentativas = tentativas + 1"
                        + " WHERE clube_id = :clube AND id = :id",
                Map.of("erro", cortar(erro), "agora", ts(agora), "clube", clubeId, "id", id));
    }

    @Override
    public List<UUID> clubesComPendentes() {
        return jdbc.getJdbcTemplate().queryForList("SELECT * FROM extracao_clubes_com_textos_pendentes()", UUID.class);
    }

    private static TextoColetado texto(ResultSet rs) throws SQLException {
        Timestamp publicado = rs.getTimestamp("publicado_em");
        return new TextoColetado(
                rs.getObject("id", UUID.class),
                rs.getObject("clube_id", UUID.class),
                rs.getObject("fonte_id", UUID.class),
                rs.getObject("coleta_id", UUID.class),
                rs.getString("chave"),
                rs.getString("url"),
                rs.getString("titulo"),
                rs.getString("texto"),
                publicado == null ? null : publicado.toInstant(),
                rs.getInt("tentativas"));
    }

    private static Timestamp ts(Instant i) {
        return i == null ? null : Timestamp.from(i);
    }

    private static String cortar(String erro) {
        String e = erro == null ? "erro sem detalhe" : erro;
        return e.length() <= TAMANHO_MAXIMO_ERRO ? e : e.substring(0, TAMANHO_MAXIMO_ERRO);
    }
}
