package br.com.gestaofutebol.compartilhado;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Rede de proteção da convenção multi-clube: falha se alguma tabela de negócio nova não tiver
 * {@code clube_id} com RLS, ou se a aplicação conectar com um papel que ignore a RLS.
 *
 * <p>Tabela nova sem {@code clube_id} só é aceita se for global por desenho e estiver em
 * {@link #TABELAS_GLOBAIS}, com justificativa.
 */
@TesteDeIntegracao
class CoberturaDeRlsIT {

    /** Tabelas sem clube_id, por desenho. Acrescentar aqui exige justificativa (e revisão). */
    private static final Set<String> TABELAS_GLOBAIS = Set.of(
            "flyway_schema_history", // controle de migrações, inacessível à aplicação
            "time_futebol", // times são globais: clubes e adversários (docs/02-modelo-de-dados.md)
            "token_renovacao", // sessão de autenticação, ligada ao usuário; lida antes de haver clube
            "token_de_senha", // link de convite ou recuperação, ligado ao usuário; lido antes do login
            "segundo_fator", // verificação em duas etapas, ligada ao usuário; lida no login, antes do clube
            "codigo_de_recuperacao", // idem
            "tentativa_de_acesso", // limite por e-mail digitado (hash), que pode nem ser de um usuário
            "clube" // o próprio tenant: isolado pela coluna id (verificado abaixo)
            );

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void todaTabelaSemClubeIdEstaNaListaDeGlobais() {
        List<String> semClubeId = jdbc.queryForList("""
                select t.table_name from information_schema.tables t
                where t.table_schema = 'public' and t.table_type = 'BASE TABLE'
                  and not exists (select 1 from information_schema.columns c
                                  where c.table_schema = 'public' and c.table_name = t.table_name
                                    and c.column_name = 'clube_id')
                """, String.class);
        assertThat(semClubeId)
                .as(
                        "Tabela sem clube_id fora da lista de globais. Adicione clube_id e RLS, ou justifique em TABELAS_GLOBAIS.")
                .allMatch(TABELAS_GLOBAIS::contains);
    }

    @Test
    void todaTabelaComClubeIdTemRlsHabilitadaEPolitica() {
        List<Map<String, Object>> tabelas = jdbc.queryForList("""
                select c.relname as tabela, c.relrowsecurity as rls,
                       (select count(*) from pg_policies p where p.schemaname = 'public' and p.tablename = c.relname) as politicas
                from pg_class c join pg_namespace n on n.oid = c.relnamespace
                where n.nspname = 'public' and c.relkind = 'r'
                  and (exists (select 1 from information_schema.columns col
                               where col.table_schema = 'public' and col.table_name = c.relname
                                 and col.column_name = 'clube_id')
                       or c.relname = 'clube')
                """);
        assertThat(tabelas).isNotEmpty();
        assertThat(tabelas)
                .as("Tabela de negócio sem RLS. Use: SELECT habilitar_isolamento_por_clube('tabela');")
                .allSatisfy(t -> {
                    assertThat(t.get("rls")).as("RLS em %s", t.get("tabela")).isEqualTo(true);
                    assertThat(((Number) t.get("politicas")).longValue())
                            .as("política em %s", t.get("tabela"))
                            .isPositive();
                });
    }

    @Test
    void aplicacaoConectaComPapelSujeitoARls() {
        Map<String, Object> papel =
                jdbc.queryForMap("select rolsuper, rolbypassrls from pg_roles where rolname = current_user");
        assertThat(papel.get("rolsuper")).as("superusuário ignora RLS").isEqualTo(false);
        assertThat(papel.get("rolbypassrls")).as("BYPASSRLS ignora RLS").isEqualTo(false);

        Integer tabelasProprias = jdbc.queryForObject("""
                select count(*) from pg_class c join pg_namespace n on n.oid = c.relnamespace
                where n.nspname = 'public' and c.relkind = 'r' and pg_get_userbyid(c.relowner) = current_user
                """, Integer.class);
        assertThat(tabelasProprias).as("o dono da tabela ignora RLS sem FORCE").isZero();
    }

    @Test
    void aplicacaoNaoAlteraOHistoricoDeMigracoes() {
        Boolean podeEscrever = jdbc.queryForObject(
                "select has_table_privilege(current_user, 'flyway_schema_history', 'INSERT')", Boolean.class);
        assertThat(podeEscrever).isFalse();
    }
}
