package br.com.gestaofutebol.privacidade;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.gestaofutebol.compartilhado.aplicacao.DadosDoAtleta;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Falha se uma tabela que aponta para o atleta não entrar na cópia dos dados pessoais (T040). Só enxerga
 * chave estrangeira: referência solta (como {@code entidade_id}) depende de quem cria a tabela.
 */
@TesteDeIntegracao
class CoberturaDosDadosDoAtletaIT {

    /** Fora da cópia do GESTOR por desenho. Acrescentar aqui exige justificativa (e revisão). */
    private static final Map<String, String> FORA =
            Map.of("lesao", "dado clínico: sai por listarLesoesDoAtleta, com perfil MEDICO e auditoria (ADR 0006)");

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    List<DadosDoAtleta> modulos;

    @Test
    void todaTabelaLigadaAoAtletaEstaNaCopiaOuTemMotivoParaNaoEstar() {
        List<String> ligadas = jdbc.queryForList("""
                select distinct c.conrelid::regclass::text from pg_constraint c
                where c.contype = 'f' and c.confrelid = 'public.atleta'::regclass
                """, String.class);
        Set<String> cobertas =
                modulos.stream().flatMap(m -> m.tabelas().stream()).collect(Collectors.toSet());

        Set<String> semDono = new TreeSet<>(ligadas);
        semDono.removeAll(cobertas);
        semDono.removeAll(FORA.keySet());

        assertThat(ligadas).hasSizeGreaterThan(5);
        assertThat(semDono)
                .as("Tabela com dado de atleta fora da cópia. Implemente DadosDoAtleta no módulo dela.")
                .isEmpty();
    }

    @Test
    void dadoClinicoNuncaEntraPelaPorta() {
        assertThat(modulos).allSatisfy(m -> assertThat(m.tabelas()).doesNotContain("lesao", "tratamento"));
    }
}
