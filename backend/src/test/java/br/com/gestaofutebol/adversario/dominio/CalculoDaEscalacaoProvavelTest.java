package br.com.gestaofutebol.adversario.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.gestaofutebol.adversario.dominio.EscalacaoProvavel.Base;
import br.com.gestaofutebol.adversario.dominio.EscalacaoProvavel.JogadorProvavel;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.Placar;
import br.com.gestaofutebol.calendario.dominio.RegulamentoDisciplinar;
import br.com.gestaofutebol.calendario.dominio.SituacaoPartida;
import br.com.gestaofutebol.ingestao.dominio.TipoDeFonte;
import br.com.gestaofutebol.verificacao.dominio.EscalacaoEmTexto;
import br.com.gestaofutebol.verificacao.dominio.FatoVerificado;
import br.com.gestaofutebol.verificacao.dominio.NivelDeConfianca;
import br.com.gestaofutebol.verificacao.dominio.OrigemDoFato;
import br.com.gestaofutebol.verificacao.dominio.SeloDoRelatorio;
import br.com.gestaofutebol.verificacao.dominio.SituacaoDoFato;
import br.com.gestaofutebol.verificacao.dominio.TipoDeFato;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** O adversário jogou em 10/05, 15/05 e 20/05 e enfrenta o clube em 01/06. */
class CalculoDaEscalacaoProvavelTest {

    private static final UUID CLUBE = UUID.randomUUID();
    private static final UUID COMPETICAO = UUID.randomUUID();
    private static final UUID ADV = UUID.randomUUID();
    private static final UUID FONTE = UUID.randomUUID();
    private static final String[] TIME_A = {
        "Goleiro Um",
        "Lateral Dir",
        "Zaga Dir",
        "Zaga Esq",
        "Lateral Esq",
        "Volante Um",
        "Meia Dir",
        "Meia Esq",
        "Ponta Dir",
        "Centro Avante",
        "Ponta Esq"
    };

    private final Partida alvo = partida("2026-06-01", false);
    private final Partida j1 = partida("2026-05-10", true);
    private final Partida j2 = partida("2026-05-15", true);
    private final Partida j3 = partida("2026-05-20", true);
    private final List<Partida> partidas = new ArrayList<>(List.of(alvo, j1, j2, j3));
    private final List<FatoVerificado> fatos = new ArrayList<>();

    @Test
    void sem_escalacao_nas_fontes_e_sem_dado_e_nunca_um_palpite() {
        noticia(TipoDeFato.LESAO_INFORMADA, "Centro Avante", null, "2026-05-25");
        EscalacaoProvavel e = calcular();
        assertThat(e.temDado()).isFalse();
        assertThat(e.semDado()).isEqualTo(CalculoDaEscalacaoProvavel.SEM_ESCALACAO);
        assertThat(e.titulares()).isEmpty();
        assertThat(e.anterior()).isNull();
        // O que se sabe continua à vista.
        assertThat(e.fora()).singleElement().satisfies(f -> assertThat(f.nome()).isEqualTo("Centro Avante"));
    }

    @Test
    void historico_usa_a_ultima_escalacao_na_formacao_mais_usada() {
        usada(j1, "4-3-3", TIME_A);
        usada(j2, "4-3-3", com(TIME_A, 10, "Ponta Nova"));
        FatoVerificado ultima = usada(j3, "4-4-2", com(TIME_A, 5, "Volante Dois"));

        EscalacaoProvavel e = calcular();

        assertThat(e.base()).isEqualTo(Base.HISTORICO);
        assertThat(e.formacao()).isEqualTo("4-3-3");
        assertThat(nomes(e)).containsExactly(com(TIME_A, 10, "Ponta Nova"));
        assertThat(e.titulares()).allSatisfy(j -> {
            assertThat(j.selo()).isEqualTo(SeloDoRelatorio.NAO_CONFIRMADO);
            assertThat(j.x()).isNotNull();
            assertThat(j.status()).isNull();
            assertThat(j.origens()).isNotEmpty();
        });
        assertThat(jogador(e, "Goleiro Um").jogosComoTitular()).isEqualTo(3);
        assertThat(jogador(e, "Goleiro Um").jogosComEscalacao()).isEqualTo(3);
        // Comparação com o último jogo usado, o 4-4-2 de 20/05.
        assertThat(e.anterior().partidaId()).isEqualTo(j3.id());
        assertThat(e.anterior().formacao()).isEqualTo("4-4-2");
        assertThat(e.anterior().entraram()).containsExactly("Volante Um", "Ponta Nova");
        assertThat(e.anterior().sairam()).containsExactly("Volante Dois", "Ponta Esq");
        assertThat(e.reservas())
                .extracting(JogadorProvavel::nome)
                .containsExactly("Volante Dois", "Ponta Esq", "Reserva Um", "Reserva Dois");
        assertThat(e.reservas().getFirst().origens()).contains(Origem.fato(ultima.id()));
    }

    @Test
    void lesionado_sai_e_entra_quem_mais_jogou_na_posicao() {
        usada(j1, "4-3-3", com(TIME_A, 9, "Avante Dois"));
        usada(j2, "4-3-3", com(TIME_A, 9, "Avante Dois"));
        usada(j3, "4-3-3", TIME_A);
        FatoVerificado lesao = noticia(TipoDeFato.LESAO_INFORMADA, "C. Avante", null, "2026-05-25");

        EscalacaoProvavel e = calcular();

        assertThat(nomes(e)).containsExactly(com(TIME_A, 9, "Avante Dois"));
        assertThat(jogador(e, "Avante Dois").observacao())
                .isEqualTo("Centro Avante está lesionado; quem mais foi titular na posição");
        assertThat(jogador(e, "Avante Dois").origens()).contains(Origem.fato(lesao.id()));
        assertThat(e.fora()).singleElement().satisfies(f -> {
            assertThat(f.status()).isEqualTo(StatusProvavel.LESIONADO);
            assertThat(f.titularNoUltimoJogo()).isTrue();
        });
        assertThat(e.reservas()).extracting(JogadorProvavel::nome).doesNotContain("Centro Avante");
    }

    @Test
    void sem_substituto_conhecido_a_vaga_fica_em_aberto() {
        usada(j3, "4-3-3", TIME_A);
        noticia(TipoDeFato.SUSPENSAO, "Goleiro Um", null, "2026-05-25");

        JogadorProvavel vaga = calcular().titulares().getFirst();

        assertThat(vaga.nome()).isNull();
        assertThat(vaga.posicao()).isEqualTo(LinhaDoCampo.GOLEIRO);
        assertThat(vaga.observacao()).isEqualTo("Goleiro Um está suspenso; sem dado de quem entra");
    }

    @Test
    void noticia_de_lesao_vence_quando_ele_volta_a_ser_relacionado_e_suspensao_antiga_vira_incerta() {
        noticia(TipoDeFato.LESAO_INFORMADA, "Centro Avante", null, "2026-05-12");
        noticia(TipoDeFato.SUSPENSAO, "Meia Fora", null, "2026-05-12");
        usada(j3, "4-3-3", TIME_A);

        EscalacaoProvavel e = calcular();

        assertThat(jogador(e, "Centro Avante").status()).isNull();
        assertThat(e.fora()).isEmpty();
    }

    @Test
    void provavel_completa_da_imprensa_vence_o_historico_e_da_o_selo_a_cada_jogador() {
        usada(j3, "4-3-3", TIME_A);
        FatoVerificado provavel = noticia(
                TipoDeFato.PROVAVEL_ESCALACAO,
                null,
                "4-3-3: Goleiro Um; Lateral Dir, Zaga Dir, Zaga Esq e Lateral Esq; Volante Um, Meia Dir e Meia Esq;"
                        + " Ponta Dir, Garoto Novo e Ponta Esq",
                "2026-05-30",
                NivelDeConfianca.OFICIAL);

        EscalacaoProvavel e = calcular();

        assertThat(e.base()).isEqualTo(Base.FONTES);
        assertThat(nomes(e)).containsExactly(com(TIME_A, 9, "Garoto Novo"));
        assertThat(e.titulares()).allMatch(j -> j.selo() == SeloDoRelatorio.CONFIRMADO_OFICIAL);
        assertThat(e.origens()).containsExactly(Origem.fato(provavel.id()));
        assertThat(e.anterior().entraram()).containsExactly("Garoto Novo");
        assertThat(e.anterior().sairam()).containsExactly("Centro Avante");
    }

    @Test
    void oficial_mais_antiga_vale_mais_que_rumor_mais_novo_e_lesao_posterior_tira_o_jogador() {
        usada(j3, "4-3-3", TIME_A);
        String texto = "4-3-3: Goleiro Um; Lateral Dir, Zaga Dir, Zaga Esq e Lateral Esq; Volante Um, Meia Dir e"
                + " Meia Esq; Ponta Dir, %s e Ponta Esq";
        noticia(
                TipoDeFato.PROVAVEL_ESCALACAO,
                null,
                texto.formatted("Centro Avante"),
                "2026-05-28",
                NivelDeConfianca.OFICIAL);
        noticia(TipoDeFato.PROVAVEL_ESCALACAO, null, texto.formatted("Garoto Novo"), "2026-05-30");
        assertThat(nomes(calcular())).containsExactly(TIME_A);

        noticia(TipoDeFato.LESAO_INFORMADA, "Centro Avante", null, "2026-05-31");
        assertThat(calcular().titulares().get(9).nome()).isNull();
    }

    @Test
    void provavel_de_antes_do_ultimo_jogo_contestada_ou_incompleta_nao_define_os_onze() {
        usada(j3, "4-3-3", TIME_A);
        noticia(
                TipoDeFato.PROVAVEL_ESCALACAO,
                null,
                "A B; C D, E F, G H e I J; K L, M N e O P; Q R, S T e U V".replace(" e ", ", "),
                "2026-05-18");
        FatoVerificado parcial =
                noticia(TipoDeFato.PROVAVEL_ESCALACAO, null, "O técnico deve escalar Ponta Dir", "2026-05-30");

        EscalacaoProvavel e = calcular();

        assertThat(e.base()).isEqualTo(Base.HISTORICO);
        assertThat(nomes(e)).containsExactly(TIME_A);
        assertThat(parcial).isNotNull();
    }

    @Test
    void sem_formacao_na_fonte_os_titulares_saem_sem_lugar_no_campo() {
        usada(j3, null, TIME_A);
        EscalacaoProvavel e = calcular();
        assertThat(e.formacao()).isNull();
        assertThat(e.titulares()).hasSize(11).allMatch(j -> j.x() == null && j.y() == null);
        assertThat(e.titulares().getFirst().posicao()).isEqualTo(LinhaDoCampo.GOLEIRO);
    }

    @Test
    void cartoes_so_com_a_cobertura_de_todos_os_jogos() {
        usada(j2, "4-3-3", TIME_A);
        usada(j3, "4-3-3", TIME_A);
        cartao(j2, "Meia Dir", "AMARELO");
        Metrica<CartoesDoJogador> parcial = jogador(calcular(), "Meia Dir").cartoes();
        assertThat(parcial.temDado()).isFalse();
        assertThat(parcial.semDado()).contains("2 dos 3 jogos");

        usada(j1, "4-3-3", TIME_A);
        cartao(j1, "Meia Dir", "AMARELO");
        EscalacaoProvavel e = calcular();
        assertThat(jogador(e, "Meia Dir").cartoes().valor()).isEqualTo(new CartoesDoJogador(2, 0, true));
        assertThat(jogador(e, "Meia Dir").status()).isEqualTo(StatusProvavel.PENDURADO);
        assertThat(jogador(e, "Meia Esq").cartoes().valor()).isEqualTo(new CartoesDoJogador(0, 0, false));
    }

    @Test
    void cartao_de_nome_parecido_que_nao_casa_deixa_a_conta_sem_dado_em_vez_de_zero() {
        for (Partida p : List.of(j1, j2, j3)) {
            usada(p, "4-3-3", TIME_A);
        }
        cartao(j1, "Carlos Meia Dir", "AMARELO");
        EscalacaoProvavel e = calcular();
        assertThat(jogador(e, "Meia Dir").cartoes().semDado()).contains("Carlos Meia Dir");
        assertThat(jogador(e, "Goleiro Um").cartoes().valor()).isEqualTo(new CartoesDoJogador(0, 0, false));
    }

    @Test
    void terceiro_amarelo_suspende_e_tira_da_escalacao_mas_jogo_no_meio_cumpre() {
        for (Partida p : List.of(j1, j2, j3)) {
            usada(p, "4-3-3", TIME_A);
            cartao(p, "Meia Dir", "AMARELO");
        }
        cartao(j1, "Meia Esq", "AMARELO");
        cartao(j2, "Meia Esq", "AMARELO");
        // O relatório diz o mesmo que o campo: um suspenso e um pendurado.
        assertThat(new CalculoDaEscalacaoProvavel(5).cartoes(entrada()).valor())
                .extracting(
                        CalculoDaEscalacaoProvavel.JogadorComCartoes::nome,
                        c -> c.cartoes().jogosDeSuspensao(),
                        c -> c.cartoes().pendurado())
                .containsExactly(
                        org.assertj.core.api.Assertions.tuple("Meia Dir", 1, false),
                        org.assertj.core.api.Assertions.tuple("Meia Esq", 0, true));
        EscalacaoProvavel e = calcular();
        assertThat(e.fora()).singleElement().satisfies(f -> {
            assertThat(f.nome()).isEqualTo("Meia Dir");
            assertThat(f.status()).isEqualTo(StatusProvavel.SUSPENSO);
        });
        assertThat(nomes(e)).doesNotContain("Meia Dir");

        partidas.add(partida("2026-05-27", false));
        assertThat(nomes(calcular())).contains("Meia Dir");
    }

    @Test
    void escalacao_publicada_do_proprio_jogo_vale_acima_de_tudo() {
        usada(j3, "4-3-3", TIME_A);
        noticia(TipoDeFato.LESAO_INFORMADA, "Garoto Novo", null, "2026-05-31");
        usada(alvo, "4-3-3", com(TIME_A, 9, "Garoto Novo"));
        EscalacaoProvavel e = calcular();
        assertThat(e.base()).isEqualTo(Base.JOGO);
        assertThat(nomes(e)).contains("Garoto Novo");
    }

    @Test
    void fonte_ignorada_ou_a_reavaliar_nao_conta_e_mudanca_compara_formacao_e_nomes() {
        usada(j3, "4-3-3", TIME_A);
        var antes = calcular().resumo();
        assertThat(antes.desde(antes).houve()).isFalse();
        var depois = new EscalacaoProvavel.Resumo("4-4-2", List.of(com(TIME_A, 9, "Garoto Novo")));
        var mudanca = depois.desde(antes);
        assertThat(mudanca.entraram()).containsExactly("Garoto Novo");
        assertThat(mudanca.sairam()).containsExactly("Centro Avante");
        assertThat(mudanca.formacaoAntes()).isEqualTo("4-3-3");
        assertThat(mudanca.formacaoAgora()).isEqualTo("4-4-2");
        // Formação que sumiu da fonte não é mudança.
        assertThat(new EscalacaoProvavel.Resumo(null, antes.titulares())
                        .desde(antes)
                        .houve())
                .isFalse();
    }

    // --- apoio ------------------------------------------------------------------------------------------

    private EscalacaoProvavel calcular() {
        return new CalculoDaEscalacaoProvavel(5).calcular(entrada());
    }

    private CalculoDaEscalacaoProvavel.Entrada entrada() {
        Map<UUID, Integer> rodadas = new HashMap<>();
        int n = 1;
        for (Partida p : partidas.stream()
                .sorted(java.util.Comparator.comparing(Partida::dataHora))
                .toList()) {
            rodadas.put(p.id(), n++);
        }
        return new CalculoDaEscalacaoProvavel.Entrada(
                alvo,
                ADV,
                "Adversário",
                RegulamentoDisciplinar.PADRAO,
                List.copyOf(partidas),
                rodadas,
                List.copyOf(fatos));
    }

    private static List<String> nomes(EscalacaoProvavel e) {
        return e.titulares().stream().map(JogadorProvavel::nome).toList();
    }

    private static JogadorProvavel jogador(EscalacaoProvavel e, String nome) {
        return e.titulares().stream()
                .filter(j -> nome.equals(j.nome()))
                .findFirst()
                .orElseThrow();
    }

    private static String[] com(String[] time, int i, String nome) {
        String[] novo = Arrays.copyOf(time, time.length);
        novo[i] = nome;
        return novo;
    }

    private static Partida partida(String dia, boolean encerrada) {
        return new Partida(
                UUID.randomUUID(),
                CLUBE,
                COMPETICAO,
                UUID.randomUUID(),
                Instant.parse(dia + "T22:00:00Z"),
                ADV,
                UUID.randomUUID(),
                encerrada ? SituacaoPartida.ENCERRADA : SituacaoPartida.AGENDADA,
                encerrada ? new Placar(1, 0) : null,
                encerrada,
                false);
    }

    private FatoVerificado usada(Partida p, String formacao, String... nomes) {
        int[] linhas = {1, 4, 3, 3};
        String[] posicoes = {"GOLEIRO", "DEFESA", "MEIO", "ATAQUE"};
        List<EscalacaoEmTexto.Titular> titulares = new ArrayList<>();
        int i = 0;
        for (int l = 0; l < linhas.length; l++) {
            for (int c = linhas[l]; c >= 1; c--) {
                titulares.add(new EscalacaoEmTexto.Titular(
                        nomes[i++], posicoes[l], formacao == null ? null : l + 1, formacao == null ? null : c));
            }
        }
        Map<String, String> v = new HashMap<>(
                new EscalacaoEmTexto(formacao, titulares, List.of("Reserva Um", "Reserva Dois")).paraValor());
        return fato(TipoDeFato.ESCALACAO, v, p.id(), NivelDeConfianca.RUMOR);
    }

    private void cartao(Partida p, String atleta, String tipo) {
        fato(TipoDeFato.CARTAO, Map.of("atleta", atleta, "tipo", tipo), p.id(), NivelDeConfianca.RUMOR);
    }

    private FatoVerificado noticia(TipoDeFato tipo, String atleta, String valor, String dia) {
        return noticia(tipo, atleta, valor, dia, NivelDeConfianca.RUMOR);
    }

    private FatoVerificado noticia(
            TipoDeFato tipo, String atleta, String valor, String dia, NivelDeConfianca confianca) {
        Map<String, String> v = new HashMap<>();
        v.put("atleta", atleta);
        v.put("valor", valor);
        v.put("publicadoEm", dia + "T12:00:00Z");
        return fato(tipo, v, null, confianca);
    }

    private FatoVerificado fato(
            TipoDeFato tipo, Map<String, String> valor, UUID partidaId, NivelDeConfianca confianca) {
        Instant registrado = Instant.parse("2026-05-31T12:00:00Z");
        FatoVerificado f = new FatoVerificado(
                UUID.randomUUID(),
                tipo,
                "chave-" + UUID.randomUUID(),
                valor,
                "descrição",
                confianca,
                new OrigemDoFato(FONTE, "Fonte", TipoDeFonte.API_ESPORTIVA, UUID.randomUUID(), null, registrado),
                partidaId,
                null,
                List.of(ADV),
                List.of("Adversário"),
                registrado,
                registrado,
                SituacaoDoFato.VIGENTE,
                1,
                new BigDecimal("0.40"),
                false);
        fatos.add(f);
        return f;
    }
}
