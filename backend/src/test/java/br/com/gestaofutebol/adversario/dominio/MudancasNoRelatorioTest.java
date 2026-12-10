package br.com.gestaofutebol.adversario.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.gestaofutebol.adversario.dominio.RelatorioDoAdversario.Afirmacao;
import br.com.gestaofutebol.adversario.dominio.RelatorioDoAdversario.SecaoEscrita;
import br.com.gestaofutebol.verificacao.dominio.SeloDoRelatorio;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** T026: o que mudou entre duas versões, pelos itens do dossiê e não pelo texto do LLM. */
class MudancasNoRelatorioTest {

    private static final UUID PARTIDA = UUID.randomUUID();

    @Test
    void escalacao_alterada_lesao_nova_selo_mudado_e_sem_dado_que_saiu() {
        RelatorioDoAdversario antes = relatorio(
                List.of(
                        item(
                                "E1",
                                SecaoDoRelatorio.ESCALACAO,
                                "Formação mais citada pelas fontes: 4-3-3 (1 citação).",
                                SeloDoRelatorio.NAO_CONFIRMADO),
                        item(
                                "L1",
                                SecaoDoRelatorio.LESOES,
                                "Adversário: Diego Valença está lesionado.",
                                SeloDoRelatorio.NAO_CONFIRMADO)),
                List.of("Pendurados do adversário: sem dado."));
        RelatorioDoAdversario depois = relatorio(
                List.of(
                        item(
                                "E1",
                                SecaoDoRelatorio.ESCALACAO,
                                "Formação mais citada pelas fontes: 4-4-2 (2 citações).",
                                SeloDoRelatorio.IMPRENSA),
                        item(
                                "L1",
                                SecaoDoRelatorio.LESOES,
                                "Adversário: Diego Valença está lesionado.",
                                SeloDoRelatorio.IMPRENSA),
                        item(
                                "L2",
                                SecaoDoRelatorio.LESOES,
                                "Adversário: Tiago Rocha está suspenso.",
                                SeloDoRelatorio.CONFIRMADO_OFICIAL)),
                List.of());

        assertThat(MudancasNoRelatorio.entre(antes, depois))
                .containsExactly(
                        "Cartões, saiu: Pendurados do adversário: sem dado.",
                        "Lesões, novo: Adversário: Tiago Rocha está suspenso.",
                        "Lesões, selo de \"Adversário: Diego Valença está lesionado.\": Não confirmado para Imprensa",
                        "Possíveis escalações, agora: Formação mais citada pelas fontes: 4-4-2 (2 citações).");
    }

    @Test
    void comparacao_estruturada_para_a_tela_traz_o_texto_de_antes_e_os_selos() {
        RelatorioDoAdversario antes = relatorio(
                List.of(item(
                        "E1",
                        SecaoDoRelatorio.ESCALACAO,
                        "Formação mais citada pelas fontes: 4-3-3 (1 citação).",
                        SeloDoRelatorio.NAO_CONFIRMADO)),
                List.of());
        RelatorioDoAdversario depois = relatorio(
                List.of(item(
                        "E1",
                        SecaoDoRelatorio.ESCALACAO,
                        "Formação mais citada pelas fontes: 4-4-2 (2 citações).",
                        SeloDoRelatorio.IMPRENSA)),
                List.of());

        assertThat(MudancasNoRelatorio.comparar(antes, depois))
                .containsExactly(new MudancasNoRelatorio.Mudanca(
                        SecaoDoRelatorio.ESCALACAO,
                        MudancasNoRelatorio.Tipo.MUDOU,
                        "Formação mais citada pelas fontes: 4-4-2 (2 citações).",
                        "Formação mais citada pelas fontes: 4-3-3 (1 citação).",
                        SeloDoRelatorio.NAO_CONFIRMADO,
                        SeloDoRelatorio.IMPRENSA));
        assertThat(MudancasNoRelatorio.comparar(depois, depois)).isEmpty();
    }

    @Test
    void mesmos_itens_com_outra_redacao_nao_e_mudanca() {
        List<ItemDoRelatorio> itens = List.of(
                item("J1", SecaoDoRelatorio.COMO_JOGA, "Na competição: 3 jogos.", SeloDoRelatorio.NAO_CONFIRMADO));
        RelatorioDoAdversario a = relatorio(itens, List.of(), "Jogou 3 vezes.");
        RelatorioDoAdversario b = relatorio(itens, List.of(), "São 3 jogos na competição.");

        assertThat(MudancasNoRelatorio.entre(a, b)).isEmpty();
    }

    @Test
    void assunto_repetido_na_secao_vira_novo_e_saiu() {
        RelatorioDoAdversario antes = relatorio(
                List.of(
                        item("L1", SecaoDoRelatorio.LESOES, "Adversário: A está lesionado.", SeloDoRelatorio.IMPRENSA),
                        item("L2", SecaoDoRelatorio.LESOES, "Adversário: B está lesionado.", SeloDoRelatorio.IMPRENSA)),
                List.of());
        RelatorioDoAdversario depois = relatorio(
                List.of(
                        item("L1", SecaoDoRelatorio.LESOES, "Adversário: A está lesionado.", SeloDoRelatorio.IMPRENSA),
                        item("L2", SecaoDoRelatorio.LESOES, "Adversário: C está lesionado.", SeloDoRelatorio.IMPRENSA)),
                List.of());

        assertThat(MudancasNoRelatorio.entre(antes, depois))
                .containsExactly(
                        "Lesões, novo: Adversário: C está lesionado.", "Lesões, saiu: Adversário: B está lesionado.");
    }

    @Test
    void resumo_conta_afirmacoes_selos_e_sem_dado() {
        RelatorioDoAdversario r = relatorio(
                List.of(item(
                        "L1",
                        SecaoDoRelatorio.LESOES,
                        "Adversário: A está suspenso.",
                        SeloDoRelatorio.CONFIRMADO_OFICIAL)),
                List.of("Pendurados do adversário: sem dado.", "Outro: sem dado."));
        assertThat(ResumoDoRelatorio.de(r))
                .isEqualTo("1 afirmação em 1 seção (1 confirmada oficialmente); 2 pontos sem dado.");

        RelatorioDoAdversario vazio = relatorio(List.of(), List.of("Lesões: sem dado."));
        assertThat(ResumoDoRelatorio.de(vazio))
                .isEqualTo("Nenhuma afirmação: as fontes ainda não trouxeram dado do adversário; 1 ponto sem dado.");
    }

    private static ItemDoRelatorio item(String id, SecaoDoRelatorio secao, String descricao, SeloDoRelatorio selo) {
        return new ItemDoRelatorio(id, secao, null, descricao, selo, List.of());
    }

    private static RelatorioDoAdversario relatorio(List<ItemDoRelatorio> itens, List<String> semDadoEmCartoes) {
        return relatorio(itens, semDadoEmCartoes, null);
    }

    /** Uma afirmação por item, com o texto do item (ou {@code texto}), e o "sem dado" na seção de cartões. */
    private static RelatorioDoAdversario relatorio(
            List<ItemDoRelatorio> itens, List<String> semDadoEmCartoes, String texto) {
        List<SecaoEscrita> secoes = new ArrayList<>();
        for (SecaoDoRelatorio s : SecaoDoRelatorio.values()) {
            List<Afirmacao> afirmacoes = itens.stream()
                    .filter(i -> i.secao() == s)
                    .map(i -> new Afirmacao(texto == null ? i.descricao() : texto, i.selo(), List.of(i.id())))
                    .toList();
            secoes.add(new SecaoEscrita(
                    s, s.titulo(), afirmacoes, s == SecaoDoRelatorio.CARTOES ? semDadoEmCartoes : List.of()));
        }
        return new RelatorioDoAdversario(
                RelatorioDoAdversario.FORMATO_ATUAL,
                PARTIDA,
                UUID.randomUUID(),
                1,
                UUID.randomUUID(),
                "Real Planalto",
                secoes,
                itens,
                "simulado",
                "gerar-relatorio@v2",
                1,
                0);
    }
}
