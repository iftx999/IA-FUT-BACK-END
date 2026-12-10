package br.com.gestaofutebol.identidade.adaptadores.persistencia;

import br.com.gestaofutebol.identidade.dominio.TipoDeTokenDeSenha;
import br.com.gestaofutebol.identidade.dominio.TokenDeSenha;
import br.com.gestaofutebol.identidade.dominio.TokensDeSenha;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class TokensDeSenhaJdbc implements TokensDeSenha {

    private final JdbcClient jdbc;

    TokensDeSenhaJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void salvar(TokenDeSenha token, String hash) {
        jdbc.sql("""
                        insert into token_de_senha (id, usuario_id, tipo, hash, criado_em, expira_em)
                        values (:id, :usuario, :tipo, :hash, :criado, :expira)
                        """)
                .param("id", token.id())
                .param("usuario", token.usuarioId())
                .param("tipo", token.tipo().name())
                .param("hash", hash)
                .param("criado", Timestamp.from(token.criadoEm()))
                .param("expira", Timestamp.from(token.expiraEm()))
                .update();
    }

    @Override
    public Optional<TokenDeSenha> valido(String hash, Instant agora) {
        return jdbc.sql("""
                        select id, usuario_id, tipo, criado_em, expira_em from token_de_senha
                        where hash = :hash and encerrado_em is null and expira_em > :agora
                        """)
                .param("hash", hash)
                .param("agora", Timestamp.from(agora))
                .query((rs, linha) -> new TokenDeSenha(
                        rs.getObject("id", UUID.class),
                        rs.getObject("usuario_id", UUID.class),
                        TipoDeTokenDeSenha.valueOf(rs.getString("tipo")),
                        rs.getTimestamp("criado_em").toInstant(),
                        rs.getTimestamp("expira_em").toInstant()))
                .optional();
    }

    @Override
    public boolean consumir(UUID id, Instant agora) {
        return jdbc.sql("""
                                update token_de_senha set encerrado_em = :agora
                                where id = :id and encerrado_em is null and expira_em > :agora
                                """)
                        .param("id", id)
                        .param("agora", Timestamp.from(agora))
                        .update()
                == 1;
    }

    @Override
    public void encerrarDoUsuario(UUID usuarioId, Instant agora) {
        jdbc.sql("update token_de_senha set encerrado_em = :agora where usuario_id = :usuario and encerrado_em is null")
                .param("usuario", usuarioId)
                .param("agora", Timestamp.from(agora))
                .update();
    }

    @Override
    public Map<UUID, Instant> validadeDosConvites(Collection<UUID> usuarioIds) {
        if (usuarioIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, Instant> validades = new HashMap<>();
        jdbc.sql("""
                        select usuario_id, max(expira_em) as expira_em from token_de_senha
                        where tipo = 'CONVITE' and encerrado_em is null and usuario_id in (:ids)
                        group by usuario_id
                        """).param("ids", usuarioIds).query((org.springframework.jdbc.core.RowCallbackHandler)
                rs -> validades.put(
                        rs.getObject("usuario_id", UUID.class),
                        rs.getTimestamp("expira_em").toInstant()));
        return validades;
    }

    @Override
    public int apagarVencidos(Instant antesDe) {
        return jdbc.sql("delete from token_de_senha where expira_em < :antes")
                .param("antes", Timestamp.from(antesDe))
                .update();
    }
}
