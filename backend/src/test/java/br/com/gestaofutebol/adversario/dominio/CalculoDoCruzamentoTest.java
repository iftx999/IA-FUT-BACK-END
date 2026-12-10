package br.com.gestaofutebol.adversario.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.gestaofutebol.adversario.dominio.CalculoDoCruzamento.Atleta;
import br.com.gestaofutebol.adversario.dominio.CalculoDoCruzamento.EscalacaoDoClube;
import br.com.gestaofutebol.adversario.dominio.CalculoDoCruzamento.JogoDoClube;
import br.com.gestaofutebol.adversario.dominio.CalculoDoCruzamento.Titular;
import br.com.gestaofutebol.adversario.dominio.EscalacaoProvavel.JogadorFora;
import br.com.gestaofutebol.adversario.dominio.EscalacaoProvavel.JogadorProvavel;
import br.com.gestaofutebol.elenco.dominio.Posicao;
import br.com.gestaofutebol.fadiga.dominio.NivelDeFadiga;
import br.com.gestaofutebol.verificacao.dominio.SeloDoRelatorio;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** T030: riscos, atenção e vantagens calculados, cada um com origem, e "sem dado" no que falta. */
class CalculoDoCruzamentoTest {

    private static final UUID ADV = UUID.randomUUID();
    private static final Posicao[] POSICOES = {
        Posicao.GOLEIRO, Posicao.LATERAL_DIREITO, Posicao.ZAGUEIRO, Posicao.ZAGUEIRO, Posicao.LATERAL_ESQUERDO,
        Posicao.VOLANTE, Posicao.MEIO_CAMPO, Posicao.MEIO_CAMPO, Posicao.PONTA_DIREITA, Posicao.CENTROAVANTE,
        Posicao.PONTA_ESQUERDA
    };

    private final List<Atleta> elenco = new ArrayList<>();
    private final List<JogadorProvavel> rivais = new ArrayList<>();
    private final List<JogadorFora> fora = new ArrayList<>();
    private final List<JogoDoClube> jogos = new ArrayList<>();
    private final Map<UUID, SeloDoRelatorio> selos = new HashMap<>();
    private EscalacaoDoClube escalacao;
    private String formacaoDoRival = "4-4-2";
    private Metrica<Desempenho> nosso = Metrica.semDado("nenhum jogo");
    private Metrica<Desempenho> dele = Metrica.semDado("nenhum jogo");
    private Metrica<Desempenho> geralDele = Metrica.semDado("nenhum jogo");
    private final UUID fatoDoRival = UUID.randomUUID();

    @BeforeEach
    void onzeDeCadaLado() {
        for (int i = 0; i < POSICOES.length; i++) {
            elenco.add(new Atleta(UUID.randomUUID(), "Nosso " + i, POSICOES[i], null, NivelDeFadiga.BAIXA));
        }
        var lugares = DesenhoDaFormacao.lugares("4-4-2");
        for (int i = 0; i < lugares.size(); i++) {
            rivais.add(rival("Rival " + i, lugares.get(i), null, null));
        }
    }

    @Test
    void desfalques_sao_risco_e_pendurado_ou_em_retorno_e_atencao() {
        situacao(2, SituacaoNoElenco.LESIONADO);
        situacao(9, SituacaoNoElenco.SUSPENSO);
        situacao(5, SituacaoNoElenco.PENDURADO);
        situacao(6, SituacaoNoElenco.EM_RETORNO);

        Cruzamento c = calcular();

        assertThat(textos(c, TipoDeItem.RISCO))
                .containsExactly(
                        "Seu time: Nosso 2 (zagueiro) está lesionado. Outros disponíveis na posição: 1.",
                        "Seu time: Nosso 9 (centroavante) está suspenso. Nenhum outro atleta da posição está"
                                + " disponível.");
        assertThat(textos(c, TipoDeItem.ATENCAO))
                .containsExactly(
                        "Seu time: Nosso 6 (meio-campo) está em retorno de lesão.",
                        "Seu time: Nosso 5 (volante) está pendurado: mais um amarelo e cumpre suspensão.");
        assertThat(c.itens().getFirst().origens())
                .containsExactly(Origem.atleta(elenco.get(2).id()));
        assertThat(c.itens()).allMatch(i -> i.selo() == SeloDoRelatorio.CONFIRMADO_OFICIAL);
    }

    @Test
    void elenco_completo_e_vantagem_e_sem_elenco_e_sem_dado() {
        assertThat(textos(calcular(), TipoDeItem.VANTAGEM)).containsExactly(CalculoDoCruzamento.ELENCO_COMPLETO);

        elenco.clear();
        Cruzamento c = calcular();
        assertThat(c.itens()).isEmpty();
        assertThat(c.semDado()).contains(CalculoDoCruzamento.SEM_ELENCO);
    }

    @Test
    void fadiga_alta_e_risco_media_e_atencao_e_quem_esta_fora_nao_conta() {
        fadiga(8, NivelDeFadiga.ALTA);
        fadiga(10, NivelDeFadiga.ALTA);
        fadiga(5, NivelDeFadiga.MEDIA);
        fadiga(6, NivelDeFadiga.MEDIA);
        fadiga(7, NivelDeFadiga.NAO_CALCULADO);
        fadiga(9, NivelDeFadiga.ALTA);
        situacao(9, SituacaoNoElenco.LESIONADO);

        Cruzamento c = calcular();

        assertThat(textos(c, TipoDeItem.RISCO))
                .contains("Fadiga alta para o jogo: Nosso 10 (ponta esquerda), Nosso 8 (ponta direita).")
                .noneMatch(t -> t.startsWith("Fadiga") && t.contains("Nosso 9"));
        assertThat(textos(c, TipoDeItem.ATENCAO))
                .containsExactly("Fadiga média para o jogo: Nosso 5 (volante), Nosso 6 (meio-campo).");
        assertThat(c.semDado()).contains("Fadiga sem cálculo por falta de dado, em atletas disponíveis: 1.");

        for (int i = 0; i < elenco.size(); i++) {
            fadiga(i, NivelDeFadiga.NAO_CALCULADO);
        }
        assertThat(calcular().semDado()).contains(CalculoDoCruzamento.SEM_FADIGA);
    }

    @Test
    void desfalque_do_titular_adversario_e_vantagem_com_o_selo_da_fonte() {
        Origem noticia = Origem.fato(UUID.randomUUID());
        fora.add(new JogadorFora("Caio", StatusProvavel.SUSPENSO, SeloDoRelatorio.IMPRENSA, true, List.of(noticia)));
        fora.add(new JogadorFora(
                "Reserva", StatusProvavel.LESIONADO, SeloDoRelatorio.IMPRENSA, false, List.of(noticia)));
        rivais.set(3, com(rivais.get(3), StatusProvavel.PENDURADO, null));
        rivais.set(4, com(rivais.get(4), StatusProvavel.INCERTO, null));

        Cruzamento c = calcular();

        var item = c.itens().stream()
                .filter(i -> i.descricao().startsWith("Adversário sem"))
                .toList();
        assertThat(item).singleElement().satisfies(i -> {
            assertThat(i.tipo()).isEqualTo(TipoDeItem.VANTAGEM);
            assertThat(i.descricao()).isEqualTo("Adversário sem Caio, titular no último jogo: está suspenso.");
            assertThat(i.selo()).isEqualTo(SeloDoRelatorio.IMPRENSA);
            assertThat(i.origens()).containsExactly(noticia);
        });
        assertThat(textos(c, TipoDeItem.ATENCAO))
                .containsExactly(
                        "Adversário: Rival 3, titular provável, está pendurado.",
                        "Adversário: Rival 4, titular provável, é dúvida para o jogo.");
    }

    @Test
    void confronto_direto_encontra_quem_ocupa_o_mesmo_lado_do_campo() {
        escalar();
        // Rival 4 é o lateral esquerdo deles (último da linha de quatro): joga no nosso lado direito de ataque.
        rivais.set(4, com(rivais.get(4), null, "Caio"));
        // Nosso lateral esquerdo, com fadiga alta, pega o atacante da direita deles (o primeiro da dupla).
        fadiga(4, NivelDeFadiga.ALTA);
        situacao(5, SituacaoNoElenco.PENDURADO);

        Cruzamento c = calcular();

        assertThat(textos(c, TipoDeItem.VANTAGEM))
                .contains("Confronto direto no seu ataque, pelo lado direito: Nosso 8 enfrenta Rival 4, que entra no"
                        + " lugar de Caio.");
        assertThat(textos(c, TipoDeItem.RISCO))
                .contains("Confronto direto na sua defesa, pelo lado esquerdo: Nosso 4, com fadiga alta, enfrenta"
                        + " Rival 9.");
        assertThat(textos(c, TipoDeItem.ATENCAO))
                .anyMatch(t -> t.startsWith(
                        "Confronto direto no meio-campo, pela faixa central: Nosso 5, pendurado, enfrenta Rival "));
        assertThat(c.itens())
                .filteredOn(i -> i.descricao().contains("Nosso 4,"))
                .singleElement()
                .satisfies(i -> {
                    assertThat(i.selo()).isEqualTo(SeloDoRelatorio.NAO_CONFIRMADO);
                    assertThat(i.origens())
                            .containsExactly(Origem.atleta(elenco.get(4).id()), Origem.fato(fatoDoRival));
                });
    }

    @Test
    void vaga_em_aberto_e_vantagem_sem_inventar_quem_entra() {
        escalar();
        var vaga = rivais.get(4);
        rivais.set(
                4,
                new JogadorProvavel(
                        null,
                        vaga.posicao(),
                        vaga.x(),
                        vaga.y(),
                        vaga.selo(),
                        null,
                        null,
                        vaga.cartoes(),
                        0,
                        3,
                        null,
                        "Caio",
                        vaga.origens()));

        assertThat(textos(calcular(), TipoDeItem.VANTAGEM))
                .contains("Confronto direto no seu ataque, pelo lado direito: Nosso 8 enfrenta a vaga deixada por Caio,"
                        + " sem substituto conhecido.");
    }

    @Test
    void numero_no_meio_campo_e_titular_que_nao_pode_jogar() {
        escalar();
        situacao(3, SituacaoNoElenco.SUSPENSO);

        Cruzamento c = calcular();

        assertThat(textos(c, TipoDeItem.RISCO))
                .contains(
                        "Número de jogadores no meio-campo: 3 do seu time (4-3-3) e 4 do adversário (4-4-2, formação"
                                + " provável).",
                        "Escalação do seu time: Nosso 3 (zagueiro) está entre os titulares, mas está suspenso.");

        formacaoDoRival = "4-3-3";
        assertThat(textos(calcular(), TipoDeItem.RISCO)).noneMatch(t -> t.startsWith("Número de jogadores"));
    }

    @Test
    void sem_escalacao_de_um_dos_lados_nao_ha_confronto() {
        assertThat(calcular().semDado()).contains(CalculoDoCruzamento.SEM_ESCALACAO_DO_CLUBE);

        escalar();
        rivais.clear();
        formacaoDoRival = null;
        Cruzamento c = calcular();
        assertThat(c.semDado())
                .contains(
                        "Confrontos diretos: sem dado. " + CalculoDaEscalacaoProvavel.SEM_ESCALACAO + ".",
                        "Seu time contra a formação do adversário: sem dado. A formação provável dele não é"
                                + " conhecida.");
        assertThat(c.itens()).noneMatch(i -> i.descricao().startsWith("Confronto"));
    }

    @Test
    void gols_viram_vantagem_ou_risco_so_com_amostra_e_diferenca_minimas() {
        UUID j1 = UUID.randomUUID();
        UUID j2 = UUID.randomUUID();
        selos.put(j1, SeloDoRelatorio.CONFIRMADO_OFICIAL);
        selos.put(j2, SeloDoRelatorio.IMPRENSA);
        nosso = Metrica.de(desempenho(4, 8, 4), List.of(Origem.partida(j1)));
        dele = Metrica.de(desempenho(5, 5, 9), List.of(Origem.partida(j2)));
        geralDele = Metrica.de(desempenho(10, 18, 12), List.of(Origem.partida(j2)));

        Cruzamento c = calcular();

        assertThat(textos(c, TipoDeItem.VANTAGEM))
                .contains(
                        "Gols marcados por jogo: seu time, 2,00 como mandante (4 jogos); adversário, 1,00 como"
                                + " visitante (5 jogos).",
                        "Gols sofridos por jogo: seu time, 1,00 como mandante (4 jogos); adversário, 1,80 como"
                                + " visitante (5 jogos).",
                        "Adversário sofre como visitante: 1,80 gols por jogo em 5 jogos, acima da média geral dele na"
                                + " competição (1,20).",
                        "Adversário marca como visitante: 1,00 gols por jogo em 5 jogos, abaixo da média geral dele na"
                                + " competição (1,80).");
        // Vale o selo mais fraco entre as partidas dos dois times.
        assertThat(c.itens())
                .filteredOn(i -> i.descricao().startsWith("Gols marcados"))
                .singleElement()
                .extracting(Cruzamento.Item::selo)
                .isEqualTo(SeloDoRelatorio.IMPRENSA);

        // Diferença abaixo da mínima (0,20) não vira item; a favor do adversário, vira risco.
        dele = Metrica.de(desempenho(5, 11, 1), List.of(Origem.partida(j2)));
        geralDele = dele;
        c = calcular();
        assertThat(c.itens()).noneMatch(i -> i.descricao().startsWith("Gols marcados"));
        assertThat(textos(c, TipoDeItem.RISCO)).anyMatch(t -> t.startsWith("Gols sofridos por jogo"));

        dele = Metrica.de(desempenho(2, 5, 1), List.of(Origem.partida(j2)));
        assertThat(calcular().semDado())
                .contains("Comparação de gols entre os dois times: sem dado. Cada um precisa de pelo menos 3 jogos no"
                        + " mando deste jogo (seu time como mandante: 4; adversário como visitante: 2).");
    }

    @Test
    void historico_contra_a_formacao_do_adversario() {
        jogo(2, 0, "4-4-2");
        jogo(1, 1, "4-4-2");
        jogo(0, 3, "4-3-3");
        assertThat(calcular().semDado())
                .contains("Seu time contra a formação do adversário (4-4-2): sem dado. São precisos pelo menos 3 jogos"
                        + " contra ela com escalação na fonte; há 2.");

        jogo(3, 1, "4-4-2");
        Cruzamento c = calcular();
        assertThat(c.itens())
                .filteredOn(i -> i.descricao().startsWith("Seu time contra"))
                .singleElement()
                .satisfies(i -> {
                    assertThat(i.tipo()).isEqualTo(TipoDeItem.VANTAGEM);
                    assertThat(i.descricao())
                            .isEqualTo("Seu time contra a formação do adversário (4-4-2, provável): 3 jogos, 2"
                                    + " vitórias, 1 empate e 0 derrotas; 6 gols pró e 2 contra.");
                    assertThat(i.origens())
                            .contains(Origem.fato(jogos.getFirst().fatoDaFormacao()));
                });
    }

    @Test
    void configuracao_invalida_e_recusada() {
        assertThatThrownBy(() -> new CalculoDoCruzamento(0, BigDecimal.ONE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CalculoDoCruzamento(3, BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private Cruzamento calcular() {
        var base = RelatorioDeTeste.dossieCompleto().dossie();
        var dossie = new DossieDoAdversario(
                base.formato(),
                base.partidaId(),
                base.competicaoId(),
                ADV,
                "Adversário",
                base.referenciaEm(),
                base.forma(),
                geralDele,
                Metrica.semDado("nenhum jogo"),
                dele,
                base.formacoes(),
                base.maisUtilizados(),
                List.of(),
                base.bolaParada());
        var provavel = new EscalacaoProvavel(
                base.partidaId(),
                ADV,
                "Adversário",
                rivais.isEmpty() ? null : EscalacaoProvavel.Base.HISTORICO,
                formacaoDoRival,
                rivais.isEmpty() ? CalculoDaEscalacaoProvavel.SEM_ESCALACAO : null,
                rivais,
                List.of(),
                fora,
                null,
                List.of(Origem.fato(fatoDoRival)));
        return new CalculoDoCruzamento(3, new BigDecimal("0.25"))
                .calcular(new CalculoDoCruzamento.Entrada(
                        dossie, true, nosso, selos, provavel, elenco, false, escalacao, jogos));
    }

    private void escalar() {
        // Os lugares do 4-3-3 do campo tático do clube.
        double[][] xy = {
            {50, 6}, {85, 26}, {62, 21}, {38, 21}, {15, 26}, {50, 40}, {72, 52}, {28, 52}, {82, 75}, {50, 82}, {18, 75}
        };
        List<Titular> titulares = new ArrayList<>();
        for (int i = 0; i < xy.length; i++) {
            titulares.add(new Titular(elenco.get(i).id(), xy[i][0], xy[i][1]));
        }
        escalacao = new EscalacaoDoClube("4-3-3", titulares);
    }

    private void situacao(int i, SituacaoNoElenco s) {
        Atleta a = elenco.get(i);
        elenco.set(i, new Atleta(a.id(), a.nome(), a.posicao(), s, a.fadiga()));
    }

    private void fadiga(int i, NivelDeFadiga nivel) {
        Atleta a = elenco.get(i);
        elenco.set(i, new Atleta(a.id(), a.nome(), a.posicao(), a.situacao(), nivel));
    }

    private void jogo(int pro, int contra, String formacao) {
        UUID id = UUID.randomUUID();
        selos.put(id, SeloDoRelatorio.CONFIRMADO_OFICIAL);
        jogos.add(new JogoDoClube(id, pro, contra, formacao, UUID.randomUUID(), SeloDoRelatorio.NAO_CONFIRMADO));
    }

    private JogadorProvavel rival(String nome, DesenhoDaFormacao.Lugar lugar, StatusProvavel status, String substitui) {
        return new JogadorProvavel(
                nome,
                lugar.linha(),
                lugar.x(),
                lugar.y(),
                SeloDoRelatorio.NAO_CONFIRMADO,
                status,
                status == null ? null : SeloDoRelatorio.IMPRENSA,
                Metrica.semDado("sem cartões"),
                1,
                3,
                null,
                substitui,
                List.of(Origem.fato(fatoDoRival)));
    }

    private JogadorProvavel com(JogadorProvavel j, StatusProvavel status, String substitui) {
        return rival(j.nome(), new DesenhoDaFormacao.Lugar(j.posicao(), j.x(), j.y()), status, substitui);
    }

    /** {@code jogos} com estes gols no total; o resultado de cada jogo não importa aqui. */
    private static Desempenho desempenho(int jogos, int pro, int contra) {
        List<JogoRecente> lista = new ArrayList<>();
        for (int i = 0; i < jogos; i++) {
            lista.add(new JogoRecente(
                    UUID.randomUUID(),
                    Instant.EPOCH,
                    true,
                    UUID.randomUUID(),
                    "Outro",
                    i == 0 ? pro : 0,
                    i == 0 ? contra : 0,
                    Resultado.EMPATE));
        }
        return Desempenho.de(lista);
    }

    private static List<String> textos(Cruzamento c, TipoDeItem tipo) {
        return c.itens().stream()
                .filter(i -> i.tipo() == tipo)
                .map(Cruzamento.Item::descricao)
                .toList();
    }
}
