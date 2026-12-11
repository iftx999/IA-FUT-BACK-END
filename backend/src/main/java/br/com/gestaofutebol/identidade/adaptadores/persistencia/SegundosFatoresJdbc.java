package br.com.gestaofutebol.identidade.adaptadores.persistencia;

import br.com.gestaofutebol.compartilhado.adaptadores.seguranca.Cifra;
import br.com.gestaofutebol.identidade.adaptadores.seguranca.PropriedadesSeguranca;
import br.com.gestaofutebol.identidade.dominio.CodigoDeRecuperacao;
import br.com.gestaofutebol.identidade.dominio.SegundoFator;
import br.com.gestaofutebol.identidade.dominio.SegundosFatores;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Segredo cifrado e códigos só como resumo com chave: uma cópia do banco, sozinha, não serve para entrar. */
@Repository
class SegundosFatoresJdbc implements SegundosFatores {

    private final JdbcClient jdbc;
    private final Cifra cifra;

    SegundosFatoresJdbc(JdbcClient jdbc, PropriedadesSeguranca propriedades) {
        this.jdbc = jdbc;
        this.cifra = new Cifra(propriedades.segundoFator().chave(), "segundo-fator", "SEGUNDO_FATOR_CHAVE");
    }

    @Override
    public Optional<SegundoFator> doUsuario(UUID usuarioId) {
        return jdbc.sql("select segredo, ativado_em from segundo_fator where usuario_id = :usuario")
                .param("usuario", usuarioId)
                .query((rs, linha) -> {
                    Timestamp ativado = rs.getTimestamp("ativado_em");
                    return new SegundoFator(
                            usuarioId,
                            cifra.abrir(rs.getBytes("segredo"), usuarioId),
                            ativado == null ? null : ativado.toInstant());
                })
                .optional();
    }

    @Override
    public boolean ativo(UUID usuarioId) {
        return !ativos(List.of(usuarioId)).isEmpty();
    }

    @Override
    public Set<UUID> ativos(Collection<UUID> usuarioIds) {
        if (usuarioIds.isEmpty()) {
            return Set.of();
        }
        return jdbc.sql("select usuario_id from segundo_fator where ativado_em is not null and usuario_id in (:ids)")
                .param("ids", usuarioIds)
                .query(UUID.class)
                .set();
    }

    @Override
    public void iniciar(UUID usuarioId, String segredo, Instant agora) {
        jdbc.sql("""
                        insert into segundo_fator (usuario_id, segredo, criado_em) values (:usuario, :segredo, :agora)
                        on conflict (usuario_id) do update
                            set segredo = excluded.segredo, criado_em = excluded.criado_em, ultimo_passo = 0
                            where segundo_fator.ativado_em is null
                        """)
                .param("usuario", usuarioId)
                .param("segredo", cifra.cifrar(segredo, usuarioId))
                .param("agora", Timestamp.from(agora))
                .update();
    }

    @Override
    public boolean ativar(UUID usuarioId, long passo, Instant agora) {
        return jdbc.sql("""
                                update segundo_fator set ativado_em = :agora, ultimo_passo = :passo
                                where usuario_id = :usuario and ativado_em is null and ultimo_passo < :passo
                                """)
                        .param("usuario", usuarioId)
                        .param("passo", passo)
                        .param("agora", Timestamp.from(agora))
                        .update()
                == 1;
    }

    @Override
    public boolean usarPasso(UUID usuarioId, long passo) {
        return jdbc.sql("""
                                update segundo_fator set ultimo_passo = :passo
                                where usuario_id = :usuario and ativado_em is not null and ultimo_passo < :passo
                                """).param("usuario", usuarioId).param("passo", passo).update() == 1;
    }

    @Override
    public void trocarCodigos(UUID usuarioId, List<String> codigos) {
        jdbc.sql("delete from codigo_de_recuperacao where usuario_id = :usuario")
                .param("usuario", usuarioId)
                .update();
        for (String codigo : codigos) {
            jdbc.sql("insert into codigo_de_recuperacao (id, usuario_id, resumo) values (:id, :usuario, :resumo)")
                    .param("id", UUID.randomUUID())
                    .param("usuario", usuarioId)
                    .param("resumo", resumo(usuarioId, codigo))
                    .update();
        }
    }

    @Override
    public boolean usarCodigo(UUID usuarioId, String codigo, Instant agora) {
        return jdbc.sql("""
                                update codigo_de_recuperacao set usado_em = :agora
                                where usuario_id = :usuario and resumo = :resumo and usado_em is null
                                """)
                        .param("usuario", usuarioId)
                        .param("resumo", resumo(usuarioId, codigo))
                        .param("agora", Timestamp.from(agora))
                        .update()
                == 1;
    }

    @Override
    public int codigosRestantes(UUID usuarioId) {
        return jdbc.sql("select count(*) from codigo_de_recuperacao where usuario_id = :usuario and usado_em is null")
                .param("usuario", usuarioId)
                .query(Integer.class)
                .single();
    }

    @Override
    public boolean remover(UUID usuarioId) {
        return jdbc.sql("delete from segundo_fator where usuario_id = :usuario and ativado_em is not null")
                        .param("usuario", usuarioId)
                        .update()
                == 1;
    }

    private String resumo(UUID usuarioId, String codigo) {
        return cifra.resumo("recuperacao", usuarioId + ":" + CodigoDeRecuperacao.normalizar(codigo));
    }
}
