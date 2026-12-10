package br.com.gestaofutebol.adversario.dominio;

import static br.com.gestaofutebol.adversario.dominio.RelatorioDeTeste.*;
import static org.assertj.core.api.Assertions.assertThat;

import br.com.gestaofutebol.adversario.dominio.PlanoDoRelatorio.SecaoPlanejada;
import br.com.gestaofutebol.verificacao.dominio.SeloDoRelatorio;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** T025: do dossiê aos itens do relatório, com números já escritos, selo, origem e "sem dado". */
class MontagemDoRelatorioTest {

    @Test
    void suspenso_e_pendurado_pelos_cartoes_entram_com_origem_e_ninguem_pendurado_tambem_e_dado() {
        var base = entradaCompleta();
        UUID f = UUID.randomUUID();
        var pendurado = new CalculoDaEscalacaoProvavel.JogadorComCartoes(
                "Davi Rocha", new CartoesDoJogador(2, 0, true), SeloDoRelatorio.IMPRENSA, List.of(Origem.fato(f)));
        var suspenso = new CalculoDaEscalacaoProvavel.JogadorComCartoes(
                "Enzo Prado", new CartoesDoJogador(0, 1, false), SeloDoRelatorio.IMPRENSA, List.of(Origem.fato(f)));
        assertThat(descricoes(comCartoes(base, List.of(pendurado, suspenso), f), SecaoDoRelatorio.CARTOES))
                .anyMatch(t -> t.contains("Adversário: Enzo Prado está suspenso por cartões. [IMPRENSA]"))
                .anyMatch(t ->
                        t.contains("Adversário: Davi Rocha está pendurado, com 2 amarelos acumulados. [IMPRENSA]"));
        assertThat(descricoes(comCartoes(base, List.of(), f), SecaoDoRelatorio.CARTOES))
                .anyMatch(t -> t.contains("ninguém pendurado"));
    }

    private PlanoDoRelatorio comCartoes(
            MontagemDoRelatorio.Entrada base, List<CalculoDaEscalacaoProvavel.JogadorComCartoes> lista, UUID fato) {
        return montagem()
                .montar(new MontagemDoRelatorio.Entrada(
                        base.dossie(),
                        base.seloDosFatos(),
                        base.seloDasPartidas(),
                        base.escalacoes(),
                        base.elenco(),
                        Metrica.de(lista, List.of(Origem.fato(fato))),
                        base.cruzamento()));
    }

    @Test
    void confronto_completo_vira_itens_em_todas_as_secoes() {
        PlanoDoRelatorio plano = planoCompleto();

        assertThat(plano.secoes()).extracting(SecaoPlanejada::secao).containsExactly(SecaoDoRelatorio.values());
        assertThat(descricoes(plano, SecaoDoRelatorio.CARTOES))
                .containsExactly(
                        "C1 Adversário: Caio Lacerda está suspenso. [CONFIRMADO_OFICIAL]",
                        "C2 Seu time: Renan Sá está pendurado: mais um amarelo e cumpre suspensão. [CONFIRMADO_OFICIAL]");
        assertThat(descricoes(plano, SecaoDoRelatorio.LESOES))
                .containsExactly(
                        "L1 Adversário: Diego Valença está lesionado. [IMPRENSA]",
                        "L2 Adversário: a situação de Tiago Rocha é incerta: as fontes estão em conflito (dúvida para o"
                                + " jogo). [NAO_CONFIRMADO]");
        assertThat(descricoes(plano, SecaoDoRelatorio.ESCALACAO))
                .containsExactly(
                        "E1 Formação mais citada pelas fontes: 4-3-3 (1 citação). [NAO_CONFIRMADO]",
                        "E2 Fonte sobre a escalação: Técnico deve repetir o 4-3-3. [NAO_CONFIRMADO]");
        assertThat(descricoes(plano, SecaoDoRelatorio.COMO_JOGA))
                .containsExactly(
                        "J1 Últimos 2 jogos, do mais recente: V 2 x 0 Vila Nova (em casa, 20/05/2026); D 1 x 3 União"
                                + " (fora, 13/05/2026). [NAO_CONFIRMADO]",
                        "J2 Na competição: 2 jogos, 1 vitória, 0 empates e 1 derrota; 3 gols pró (1,50 por jogo) e 3"
                                + " contra (1,50 por jogo). [NAO_CONFIRMADO]",
                        "J3 Como mandante: 1 jogo, 1 vitória, 0 empates e 0 derrotas; 2 gols pró (2,00 por jogo) e 0"
                                + " contra (0,00 por jogo). [CONFIRMADO_OFICIAL]",
                        "J4 Como visitante: 1 jogo, 0 vitórias, 0 empates e 1 derrota; 1 gol pró (1,00 por jogo) e 3"
                                + " contra (3,00 por jogo). [NAO_CONFIRMADO]");
        assertThat(descricoes(plano, SecaoDoRelatorio.CRUZAMENTO))
                .containsExactly(
                        "X1 Seu time: Marcos Lima (zagueiro) está lesionado. [CONFIRMADO_OFICIAL]",
                        "X2 Adversário sem Caio Lacerda, titular no último jogo: está suspenso. [CONFIRMADO_OFICIAL]");
        // O tipo só existe nos itens do cruzamento (T030).
        assertThat(plano.item("X1").orElseThrow().tipo()).isEqualTo(TipoDeItem.RISCO);
        assertThat(plano.item("X2").orElseThrow().tipo()).isEqualTo(TipoDeItem.VANTAGEM);
        assertThat(plano.item("C1").orElseThrow().tipo()).isNull();
        assertThat(secao(plano, SecaoDoRelatorio.CRUZAMENTO).semDado())
                .containsExactly(CalculoDoCruzamento.SEM_ESCALACAO_DO_CLUBE);
    }

    @Test
    void cada_item_aponta_para_a_origem() {
        PlanoDoRelatorio plano = planoCompleto();

        assertThat(plano.item("L2").orElseThrow().origens())
                .containsExactly(Origem.fato(FATO_CONFLITO_A), Origem.fato(FATO_CONFLITO_B));
        assertThat(plano.item("J3").orElseThrow().origens()).containsExactly(Origem.partida(J1));
        assertThat(plano.item("X1").orElseThrow().origens()).containsExactly(Origem.atleta(ATLETA_LESIONADO));
        assertThat(plano.item("E1").orElseThrow().origens()).containsExactly(Origem.fato(FATO_FORMACAO));
        assertThat(plano.itens()).extracting(ItemDoRelatorio::id).doesNotHaveDuplicates();
    }

    @Test
    void o_que_falta_vira_sem_dado_escrito_pelo_sistema() {
        PlanoDoRelatorio plano = planoCompleto();

        assertThat(secao(plano, SecaoDoRelatorio.CARTOES).semDado())
                .containsExactly("Pendurados do adversário: sem dado. " + CalculoDoDossie.SEM_CARTOES + ".");
        assertThat(secao(plano, SecaoDoRelatorio.ESCALACAO).semDado())
                .containsExactly("Titulares e reservas prováveis: sem dado. " + CalculoDoDossie.SEM_ESCALACOES + ".");
        assertThat(secao(plano, SecaoDoRelatorio.LESOES).semDado()).isEmpty();
    }

    @Test
    void dossie_sem_dado_so_pede_ao_llm_o_cruzamento() {
        DossieDoAdversario vazio = new DossieDoAdversario(
                1,
                PARTIDA,
                UUID.randomUUID(),
                ADV,
                "Real Planalto",
                Instant.parse("2026-06-01T22:00:00Z"),
                Metrica.semDado(CalculoDoDossie.SEM_JOGOS),
                Metrica.semDado(CalculoDoDossie.SEM_JOGOS),
                Metrica.semDado(CalculoDoDossie.SEM_JOGOS_EM_CASA),
                Metrica.semDado(CalculoDoDossie.SEM_JOGOS_FORA),
                Metrica.semDado(CalculoDoDossie.SEM_FORMACAO),
                Metrica.semDado(CalculoDoDossie.SEM_ESCALACOES),
                List.of(),
                null);
        PlanoDoRelatorio plano = montagem()
                .montar(new MontagemDoRelatorio.Entrada(
                        new DossieGerado(UUID.randomUUID(), 1, Instant.now(), null, vazio),
                        Map.of(),
                        Map.of(),
                        List.of(),
                        List.of(),
                        Metrica.semDado(CalculoDoDossie.SEM_CARTOES),
                        cruzamento()));

        assertThat(plano.paraRedigir()).extracting(SecaoPlanejada::secao).containsExactly(SecaoDoRelatorio.CRUZAMENTO);
        assertThat(plano.item("X1").orElseThrow().descricao())
                .isEqualTo("Seu time: Marcos Lima (zagueiro) está lesionado.");
        assertThat(secao(plano, SecaoDoRelatorio.CARTOES).semDado())
                .containsExactly(
                        MontagemDoRelatorio.SEM_SUSPENSOS,
                        "Pendurados do adversário: sem dado. " + CalculoDoDossie.SEM_CARTOES + ".");
        assertThat(secao(plano, SecaoDoRelatorio.LESOES).semDado()).containsExactly(MontagemDoRelatorio.SEM_LESOES);
        assertThat(secao(plano, SecaoDoRelatorio.ESCALACAO).semDado()).hasSize(2);
        assertThat(secao(plano, SecaoDoRelatorio.COMO_JOGA).semDado())
                .containsExactly(
                        "Forma recente: sem dado. " + CalculoDoDossie.SEM_JOGOS + ".",
                        "Na competição: sem dado. " + CalculoDoDossie.SEM_JOGOS + ".",
                        "Como mandante: sem dado. " + CalculoDoDossie.SEM_JOGOS_EM_CASA + ".",
                        "Como visitante: sem dado. " + CalculoDoDossie.SEM_JOGOS_FORA + ".");
    }

    @Test
    void selos_pelo_mais_fraco_e_pelo_mais_forte() {
        var todos = List.of(SeloDoRelatorio.IMPRENSA, SeloDoRelatorio.CONFIRMADO_OFICIAL);
        assertThat(Selos.maisFraco(todos)).isEqualTo(SeloDoRelatorio.IMPRENSA);
        assertThat(Selos.maisForte(todos)).isEqualTo(SeloDoRelatorio.CONFIRMADO_OFICIAL);
        assertThat(Selos.maisFraco(List.of())).isEqualTo(SeloDoRelatorio.NAO_CONFIRMADO);
        assertThat(MontagemDoRelatorio.decimal(dec("1.33"))).isEqualTo("1,33");
    }

    @Test
    void bola_parada_com_penaltis_e_sem_dado_por_item() {
        UUID f1 = UUID.randomUUID();
        UUID f2 = UUID.randomUUID();
        UUID f3 = UUID.randomUUID();
        var penaltis = Metrica.de(
                new BolaParada.Penaltis(
                        3,
                        2,
                        List.of(
                                new BolaParada.CobradorDePenalti("Renato Costa", 2, 2, List.of(f1, f2)),
                                new BolaParada.CobradorDePenalti("Diego Lima", 1, 0, List.of(f3)))),
                List.of(Origem.partida(J1), Origem.partida(J2), Origem.fato(f1), Origem.fato(f2), Origem.fato(f3)));
        var bola = new BolaParada(
                penaltis, Metrica.semDado(BolaParada.SEM_FALTAS), Metrica.semDado(BolaParada.SEM_ESCANTEIOS));
        var base = entradaCompleta();
        DossieDoAdversario d = base.dossie().dossie();
        var comBola = new DossieDoAdversario(
                d.formato(),
                d.partidaId(),
                d.competicaoId(),
                d.adversarioId(),
                d.adversarioNome(),
                d.referenciaEm(),
                d.forma(),
                d.geral(),
                d.comoMandante(),
                d.comoVisitante(),
                d.formacoes(),
                d.maisUtilizados(),
                d.jogadores(),
                bola);
        PlanoDoRelatorio plano = montagem()
                .montar(new MontagemDoRelatorio.Entrada(
                        new DossieGerado(UUID.randomUUID(), 1, Instant.now(), null, comBola),
                        Map.of(
                                f1, SeloDoRelatorio.CONFIRMADO_OFICIAL,
                                f2, SeloDoRelatorio.CONFIRMADO_OFICIAL,
                                f3, SeloDoRelatorio.NAO_CONFIRMADO),
                        base.seloDasPartidas(),
                        base.escalacoes(),
                        base.elenco(),
                        base.cartoes(),
                        base.cruzamento()));

        assertThat(descricoes(plano, SecaoDoRelatorio.BOLA_PARADA))
                .containsExactly(
                        "B1 Pênaltis do adversário na competição: 3 cobranças, 2 convertidas. [NAO_CONFIRMADO]",
                        "B2 Cobrador principal de pênalti: Renato Costa, 2 cobranças e 2 convertidas."
                                + " [CONFIRMADO_OFICIAL]",
                        "B3 Também cobrou pênalti: Diego Lima, 1 cobrança e 0 convertidas. [NAO_CONFIRMADO]");
        assertThat(plano.item("B2").orElseThrow().origens()).containsExactly(Origem.fato(f1), Origem.fato(f2));
        assertThat(plano.item("B1").orElseThrow().origens()).contains(Origem.partida(J1), Origem.fato(f3));
        assertThat(secao(plano, SecaoDoRelatorio.BOLA_PARADA).semDado())
                .containsExactly(
                        "Cobranças de falta: sem dado. " + BolaParada.SEM_FALTAS + ".",
                        "Escanteios: sem dado. " + BolaParada.SEM_ESCANTEIOS + ".");
    }

    @Test
    void sem_bola_parada_cada_item_e_sem_dado_e_a_secao_nao_vai_ao_llm() {
        PlanoDoRelatorio plano = planoCompleto();

        assertThat(secao(plano, SecaoDoRelatorio.BOLA_PARADA).itens()).isEmpty();
        assertThat(secao(plano, SecaoDoRelatorio.BOLA_PARADA).semDado())
                .containsExactly(
                        "Pênaltis: sem dado. " + BolaParada.SEM_PENALTIS + ".",
                        "Cobranças de falta: sem dado. " + BolaParada.SEM_FALTAS + ".",
                        "Escanteios: sem dado. " + BolaParada.SEM_ESCANTEIOS + ".");
        assertThat(plano.paraRedigir()).extracting(SecaoPlanejada::secao).doesNotContain(SecaoDoRelatorio.BOLA_PARADA);
    }

    private static SecaoPlanejada secao(PlanoDoRelatorio plano, SecaoDoRelatorio s) {
        return plano.secoes().stream().filter(x -> x.secao() == s).findFirst().orElseThrow();
    }

    private static List<String> descricoes(PlanoDoRelatorio plano, SecaoDoRelatorio s) {
        return secao(plano, s).itens().stream()
                .map(i -> i.id() + " " + i.descricao() + " [" + i.selo() + "]")
                .toList();
    }
}
