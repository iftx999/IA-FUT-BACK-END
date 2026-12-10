package br.com.gestaofutebol.adversario.dominio;

import static br.com.gestaofutebol.adversario.dominio.RelatorioDeTeste.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.gestaofutebol.adversario.dominio.RelatorioDoAdversario.Afirmacao;
import br.com.gestaofutebol.adversario.dominio.RelatorioDoAdversario.SecaoEscrita;
import br.com.gestaofutebol.adversario.dominio.ValidacaoDoRelatorio.RelatorioRecusadoException;
import br.com.gestaofutebol.ia.dominio.NumerosDoTexto;
import br.com.gestaofutebol.ia.dominio.RelatorioRedigido;
import br.com.gestaofutebol.ia.dominio.RelatorioRedigido.Paragrafo;
import br.com.gestaofutebol.ia.dominio.RelatorioRedigido.Secao;
import br.com.gestaofutebol.verificacao.dominio.SeloDoRelatorio;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** T025: a validação final confere afirmações, números e selos contra o plano antes de publicar. */
class ValidacaoDoRelatorioTest {

    private final ValidacaoDoRelatorio validacao = new ValidacaoDoRelatorio();
    private final PlanoDoRelatorio plano = planoCompleto();

    /** Texto que o LLM poderia escrever para o confronto completo. */
    private static List<Secao> texto() {
        return new ArrayList<>(List.of(
                new Secao(
                        "CARTOES",
                        List.of(
                                p("Caio Lacerda cumpre suspensão.", "C1"),
                                p("Do seu lado, Renan Sá está pendurado.", "C2"))),
                new Secao(
                        "LESOES",
                        List.of(
                                p("Segundo mais de uma fonte da imprensa, Diego Valença está lesionado.", "L1"),
                                p("Tiago Rocha é dúvida: as fontes estão em conflito.", "L2"))),
                new Secao("ESCALACAO", List.of(p("Sem confirmação, o 4-3-3 é a formação citada.", "E1", "E2"))),
                new Secao(
                        "COMO_JOGA",
                        List.of(
                                p("Em casa venceu o único jogo por 2 x 0, sem sofrer gol.", "J3"),
                                p(
                                        "Fora sofreu 3 gols em 1 jogo; na competição a média é 1,50 gol sofrido.",
                                        "J4",
                                        "J2"))),
                new Secao(
                        "CRUZAMENTO",
                        List.of(p("Seu time não terá Marcos Lima; o adversário não terá Caio Lacerda.", "X1", "C1")))));
    }

    @Test
    void relatorio_valido_tem_selo_e_fonte_em_cada_afirmacao() {
        RelatorioDoAdversario r = validacao.validar(plano, redigido(texto()));

        assertThat(r.secoes()).extracting(SecaoEscrita::secao).containsExactly(SecaoDoRelatorio.values());
        List<Afirmacao> todas =
                r.secoes().stream().flatMap(s -> s.afirmacoes().stream()).toList();
        assertThat(todas).hasSize(8).allSatisfy(a -> {
            assertThat(a.itens()).isNotEmpty();
            assertThat(a.selo()).isNotNull();
        });
        // Selo da afirmação: o mais fraco entre os itens citados.
        assertThat(afirmacao(r, "Em casa")).extracting(Afirmacao::selo).isEqualTo(SeloDoRelatorio.CONFIRMADO_OFICIAL);
        assertThat(afirmacao(r, "Segundo mais de uma"))
                .extracting(Afirmacao::selo)
                .isEqualTo(SeloDoRelatorio.IMPRENSA);
        assertThat(afirmacao(r, "Seu time não terá"))
                .extracting(Afirmacao::selo)
                .isEqualTo(SeloDoRelatorio.CONFIRMADO_OFICIAL);
        assertThat(afirmacao(r, "Tiago Rocha")).extracting(Afirmacao::selo).isEqualTo(SeloDoRelatorio.NAO_CONFIRMADO);
        assertThat(r.fatosCitados())
                .contains(
                        FATO_SUSPENSAO, FATO_LESAO, FATO_CONFLITO_A, FATO_CONFLITO_B, FATO_FORMACAO, FATO_RESULTADO_J1);
        assertThat(r.secoes().getFirst().semDado()).hasSize(1);
        assertThat(r.modelo()).isEqualTo("simulado");
        assertThat(r.dossieVersao()).isEqualTo(3);
        assertThat(r.paragrafosRemovidos()).isZero();
    }

    @Test
    void numero_alterado_de_proposito_recusa_o_relatorio() {
        List<Secao> secoes = texto();
        secoes.set(3, new Secao("COMO_JOGA", List.of(p("Em casa venceu por 3 x 0.", "J3"))));

        assertThatThrownBy(() -> validacao.validar(plano, redigido(secoes)))
                .isInstanceOf(RelatorioRecusadoException.class)
                .satisfies(e -> assertThat(((RelatorioRecusadoException) e).motivos())
                        .contains("secoes.3.paragrafos.0: número que não está nos itens citados (3)"));
    }

    @Test
    void numero_de_outro_item_nao_vale_se_o_item_nao_foi_citado() {
        List<Secao> secoes = texto();
        // 1,50 está no J2, mas o parágrafo só cita o J3.
        secoes.set(3, new Secao("COMO_JOGA", List.of(p("Em casa sofre 1,50 gol por jogo.", "J3"))));

        assertThatThrownBy(() -> validacao.validar(plano, redigido(secoes)))
                .isInstanceOf(RelatorioRecusadoException.class)
                .hasMessageContaining("(1.50)");
    }

    @Test
    void virgula_e_ponto_decimal_valem_o_mesmo() {
        List<Secao> secoes = texto();
        secoes.set(3, new Secao("COMO_JOGA", List.of(p("Média de 1.50 gol sofrido por jogo.", "J2"))));

        assertThat(validacao.validar(plano, redigido(secoes)).secoes().get(3).afirmacoes())
                .hasSize(1);
    }

    @Test
    void afirmacao_sem_citacao_e_removida() {
        List<Secao> secoes = texto();
        secoes.set(
                1,
                new Secao(
                        "LESOES",
                        List.of(
                                p("Diego Valença está lesionado.", "L1"),
                                new Paragrafo("O adversário costuma poupar titulares.", List.of()))));

        RelatorioDoAdversario r = validacao.validar(plano, redigido(secoes));

        assertThat(r.paragrafosRemovidos()).isEqualTo(1);
        assertThat(r.secoes().get(1).afirmacoes())
                .extracting(Afirmacao::texto)
                .containsExactly("Diego Valença está lesionado.");
    }

    @Test
    void sugestao_sem_item_calculado_do_cruzamento_e_removida() {
        List<Secao> secoes = texto();
        secoes.set(
                4,
                new Secao(
                        "CRUZAMENTO",
                        List.of(
                                p("Vale considerar a ausência de Marcos Lima.", "X1"),
                                // Citam itens que existem, mas nenhum é do cruzamento, ou não citam nada.
                                p("Sem Caio Lacerda, a saída de bola deles tende a piorar.", "C1"),
                                new Paragrafo("Explorar a bola aérea.", List.of()))));

        RelatorioDoAdversario r = validacao.validar(plano, redigido(secoes));

        assertThat(r.paragrafosRemovidos()).isEqualTo(2);
        assertThat(r.secoes().getLast().afirmacoes())
                .extracting(Afirmacao::texto)
                .containsExactly("Vale considerar a ausência de Marcos Lima.");

        // Só com sugestões sem fundamento, o relatório inteiro é recusado.
        List<Secao> nenhuma = texto();
        nenhuma.set(4, new Secao("CRUZAMENTO", List.of(p("Explorar a ausência de Caio Lacerda.", "C1"))));
        assertThatThrownBy(() -> validacao.validar(plano, redigido(nenhuma)))
                .isInstanceOf(RelatorioRecusadoException.class)
                .hasMessageContaining("seção CRUZAMENTO");
    }

    @Test
    void chave_da_sugestao_vem_dos_dados_e_nao_do_texto() {
        RelatorioDoAdversario r = validacao.validar(plano, redigido(texto()));
        Afirmacao sugestao = SugestaoDescartada.sugestoesDe(r).getFirst();
        var outraRedacao = new Afirmacao("Outra redação.", sugestao.selo(), List.of("C1", "X1"));
        var outrosDados = new Afirmacao(sugestao.texto(), sugestao.selo(), List.of("X2"));

        assertThat(SugestaoDescartada.chaveDe(r, outraRedacao))
                .hasSize(64)
                .isEqualTo(SugestaoDescartada.chaveDe(r, sugestao));
        assertThat(SugestaoDescartada.chaveDe(r, outrosDados)).isNotEqualTo(SugestaoDescartada.chaveDe(r, sugestao));
    }

    @Test
    void citacao_desconhecida_secao_inventada_repetida_ou_faltando_recusam() {
        List<Secao> desconhecida = texto();
        desconhecida.set(0, new Secao("CARTOES", List.of(p("Caio Lacerda suspenso.", "Z9"))));
        assertThatThrownBy(() -> validacao.validar(plano, redigido(desconhecida)))
                .hasMessageContaining("cita item que não está no dossiê");

        List<Secao> inventada = texto();
        inventada.add(new Secao("BOLA_PARADA", List.of(p("Caio Lacerda cobra faltas.", "C1"))));
        assertThatThrownBy(() -> validacao.validar(plano, redigido(inventada)))
                .hasMessageContaining("seção não pedida");

        List<Secao> repetida = texto();
        repetida.add(new Secao("CARTOES", List.of(p("Caio Lacerda suspenso.", "C1"))));
        assertThatThrownBy(() -> validacao.validar(plano, redigido(repetida))).hasMessageContaining("seção repetida");

        List<Secao> faltando = texto();
        faltando.remove(4);
        assertThatThrownBy(() -> validacao.validar(plano, redigido(faltando)))
                .hasMessageContaining("seção CRUZAMENTO tem dados e ficou sem afirmação válida");

        List<Secao> soSemCitacao = texto();
        soSemCitacao.set(4, new Secao("CRUZAMENTO", List.of(new Paragrafo("Atenção ao meio.", List.of()))));
        assertThatThrownBy(() -> validacao.validar(plano, redigido(soSemCitacao)))
                .hasMessageContaining("seção CRUZAMENTO");
    }

    @Test
    void sem_nada_para_redigir_o_relatorio_so_tem_sem_dado() {
        var vazio = new PlanoDoRelatorio(
                dossieCompleto(),
                List.of(new PlanoDoRelatorio.SecaoPlanejada(
                        SecaoDoRelatorio.LESOES, List.of(), List.of(MontagemDoRelatorio.SEM_LESOES))));

        RelatorioDoAdversario r = validacao.validar(vazio, null);

        assertThat(r.modelo()).isNull();
        assertThat(r.tentativas()).isZero();
        assertThat(r.secoes().getFirst().afirmacoes()).isEmpty();
        assertThat(r.secoes().getFirst().semDado()).containsExactly(MontagemDoRelatorio.SEM_LESOES);
        assertThat(r.fatosCitados()).isEmpty();
    }

    @Test
    void numeros_como_no_servico_de_ia() {
        assertThat(NumerosDoTexto.de("4-3-3, 1,5 e 10")).containsExactlyInAnyOrder("4", "3", "1.5", "10");
    }

    private static Paragrafo p(String texto, String... itens) {
        return new Paragrafo(texto, List.of(itens));
    }

    private static RelatorioRedigido redigido(List<Secao> secoes) {
        return new RelatorioRedigido(secoes, "simulado", "gerar-relatorio@v2", 1);
    }

    private static Afirmacao afirmacao(RelatorioDoAdversario r, String inicio) {
        return r.secoes().stream()
                .flatMap(s -> s.afirmacoes().stream())
                .filter(a -> a.texto().startsWith(inicio))
                .findFirst()
                .orElseThrow();
    }
}
