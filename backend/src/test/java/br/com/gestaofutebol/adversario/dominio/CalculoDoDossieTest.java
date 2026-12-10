package br.com.gestaofutebol.adversario.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.Placar;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Dossiê de um conjunto de partidas calculado à mão. O adversário (ADV) enfrenta o clube em 01/06:
 *
 * <pre>
 *   01/05  ADV 2 x 1 A    casa   V
 *   05/05  B   0 x 0 ADV  fora   E
 *   10/05  ADV 1 x 3 C    casa   D
 *   15/05  D   1 x 2 ADV  fora   V
 *   20/05  ADV 0 x 0 E    casa   E
 *   25/05  F   2 x 0 ADV  fora   D
 * </pre>
 *
 * Fora do cálculo: jogo agendado, jogo encerrado depois de 01/06, jogo de outra competição e o próprio
 * jogo contra o clube.
 */
class CalculoDoDossieTest {

    private static final UUID CLUBE = UUID.randomUUID();
    private static final UUID COMPETICAO = UUID.randomUUID();
    private static final UUID OUTRA_COMPETICAO = UUID.randomUUID();
    private static final UUID ADV = UUID.randomUUID();
    private static final UUID TIME_DO_CLUBE = UUID.randomUUID();
    private static final Instant REFERENCIA = Instant.parse("2026-06-01T22:00:00Z");

    private final Partida referencia = partida(COMPETICAO, "2026-06-01", TIME_DO_CLUBE, ADV, null, null);
    private final List<Partida> partidas = new ArrayList<>();
    private final Map<UUID, List<UUID>> fatosDoResultado = new HashMap<>();
    private final List<FatoVerificado> fatos = new ArrayList<>();
    private final Map<UUID, String> nomes = new HashMap<>();
    private Partida p1, p2, p3, p4, p5, p6;

    private void jogosDoAdversario() {
        p1 = encerrada("2026-05-01", ADV, UUID.randomUUID(), 2, 1);
        p2 = encerrada("2026-05-05", UUID.randomUUID(), ADV, 0, 0);
        p3 = encerrada("2026-05-10", ADV, UUID.randomUUID(), 1, 3);
        p4 = encerrada("2026-05-15", UUID.randomUUID(), ADV, 1, 2);
        p5 = encerrada("2026-05-20", ADV, UUID.randomUUID(), 0, 0);
        p6 = encerrada("2026-05-25", UUID.randomUUID(), ADV, 2, 0);
        nomes.put(p6.mandanteId(), "Time F");
        partidas.add(partida(COMPETICAO, "2026-05-28", ADV, UUID.randomUUID(), null, null));
        partidas.add(partida(COMPETICAO, "2026-06-05", ADV, UUID.randomUUID(), 5, 0));
        partidas.add(partida(OUTRA_COMPETICAO, "2026-05-27", ADV, UUID.randomUUID(), 4, 0));
        partidas.add(referencia);
    }

    @Test
    void forma_traz_os_ultimos_jogos_do_mais_recente_com_a_origem_de_cada_um() {
        jogosDoAdversario();
        UUID fatoDoP6 = UUID.randomUUID();
        fatosDoResultado.put(p6.id(), List.of(fatoDoP6));

        Metrica<List<JogoRecente>> forma = calcular(5).forma();

        assertThat(forma.valor())
                .extracting(JogoRecente::resultado)
                .containsExactly(
                        Resultado.DERROTA, Resultado.EMPATE, Resultado.VITORIA, Resultado.DERROTA, Resultado.EMPATE);
        assertThat(forma.valor().getFirst())
                .isEqualTo(new JogoRecente(
                        p6.id(), p6.dataHora(), false, p6.mandanteId(), "Time F", 0, 2, Resultado.DERROTA));
        assertThat(forma.origens())
                .startsWith(Origem.partida(p6.id()), Origem.fato(fatoDoP6), Origem.partida(p5.id()))
                .hasSize(6)
                .doesNotContain(Origem.partida(p1.id()));
        assertThat(calcular(3).forma().valor()).hasSize(3);
    }

    @Test
    void desempenho_geral_como_mandante_e_como_visitante() {
        jogosDoAdversario();
        DossieDoAdversario d = calcular(5);

        assertThat(d.geral().valor()).isEqualTo(new Desempenho(6, 2, 2, 2, 5, 7, dec("0.83"), dec("1.17")));
        assertThat(d.comoMandante().valor()).isEqualTo(new Desempenho(3, 1, 1, 1, 3, 4, dec("1.00"), dec("1.33")));
        assertThat(d.comoVisitante().valor()).isEqualTo(new Desempenho(3, 1, 1, 1, 2, 3, dec("0.67"), dec("1.00")));
        assertThat(d.comoMandante().origens())
                .containsExactly(Origem.partida(p5.id()), Origem.partida(p3.id()), Origem.partida(p1.id()));
        assertThat(d.geral().origens()).hasSize(6);
        assertThat(d.referenciaEm()).isEqualTo(REFERENCIA);
        assertThat(d.adversarioId()).isEqualTo(ADV);
        assertThat(d.formato()).isEqualTo(DossieDoAdversario.FORMATO_ATUAL);
    }

    @Test
    void mais_utilizados_conta_os_titulares_das_escalacoes_dos_jogos_recentes() {
        jogosDoAdversario();
        FatoVerificado f5 = escalacao(p5, "Avante Um");
        escalacao(p6, "Avante Dois");
        FatoVerificado f4 = escalacao(p4, "A. Um");
        escalacao(p1, "Fora Da Janela");

        DossieDoAdversario d = calcular(5);

        assertThat(d.maisUtilizados().valor()).hasSize(11).contains("Avante Um", "Titular 10");
        assertThat(d.maisUtilizados().valor()).doesNotContain("Avante Dois", "A. Um", "Fora Da Janela");
        assertThat(d.maisUtilizados().origens())
                .hasSize(6)
                .contains(Origem.partida(p5.id()), Origem.fato(f5.id()), Origem.fato(f4.id()));
    }

    private FatoVerificado escalacao(Partida p, String ultimo) {
        List<EscalacaoEmTexto.Titular> titulares = new ArrayList<>();
        for (int i = 0; i < 11; i++) {
            titulares.add(new EscalacaoEmTexto.Titular(i == 10 ? ultimo : "Titular " + (i + 1), null, null, null));
        }
        FatoVerificado modelo = fato(TipoDeFato.ESCALACAO, null, null, "2026-05-30");
        fatos.remove(modelo);
        FatoVerificado f = new FatoVerificado(
                modelo.id(),
                modelo.tipo(),
                modelo.chaveExterna(),
                new EscalacaoEmTexto(null, titulares, List.of()).paraValor(),
                modelo.descricao(),
                modelo.confianca(),
                modelo.origem(),
                p.id(),
                null,
                modelo.times(),
                modelo.nomesDosTimes(),
                modelo.registradoEm(),
                modelo.atualizadoEm(),
                modelo.situacao(),
                modelo.fontesIndependentes(),
                modelo.pesoDaFonte(),
                modelo.reavaliar());
        fatos.add(f);
        return f;
    }

    @Test
    void sem_jogos_nem_fatos_tudo_sai_sem_dado_e_nada_e_estimado() {
        partidas.add(referencia);
        DossieDoAdversario d = calcular(5);

        assertThat(d.forma().temDado()).isFalse();
        assertThat(d.forma().semDado()).isEqualTo(CalculoDoDossie.SEM_JOGOS);
        assertThat(d.forma().valor()).isNull();
        assertThat(d.geral().semDado()).isEqualTo(CalculoDoDossie.SEM_JOGOS);
        assertThat(d.comoMandante().semDado()).isEqualTo(CalculoDoDossie.SEM_JOGOS_EM_CASA);
        assertThat(d.comoVisitante().semDado()).isEqualTo(CalculoDoDossie.SEM_JOGOS_FORA);
        assertThat(d.formacoes().semDado()).isEqualTo(CalculoDoDossie.SEM_FORMACAO);
        assertThat(d.maisUtilizados().semDado()).isEqualTo(CalculoDoDossie.SEM_ESCALACOES);
        assertThat(d.jogadores()).isEmpty();
    }

    @Test
    void so_jogos_fora_deixa_o_desempenho_em_casa_sem_dado() {
        encerrada("2026-05-05", UUID.randomUUID(), ADV, 1, 1);
        DossieDoAdversario d = calcular(5);
        assertThat(d.comoVisitante().valor().jogos()).isEqualTo(1);
        assertThat(d.comoMandante().semDado()).isEqualTo(CalculoDoDossie.SEM_JOGOS_EM_CASA);
    }

    @Test
    void formacao_mais_citada_pelas_fontes_validas_e_as_variacoes() {
        FatoVerificado a = fato(TipoDeFato.PROVAVEL_ESCALACAO, null, "4-3-3 com Fulano no meio", "2026-05-30");
        FatoVerificado b = fato(TipoDeFato.MUDANCA_TATICA, null, "vai trocar para o 3-5-2", "2026-05-29");
        FatoVerificado c = fato(TipoDeFato.PROVAVEL_ESCALACAO, null, "4 - 3 - 3", "2026-05-20");
        fato(TipoDeFato.PROVAVEL_ESCALACAO, null, "4-4-2", "2026-05-31", SituacaoDoFato.SUBSTITUIDO, false);
        fato(TipoDeFato.PROVAVEL_ESCALACAO, null, "5-3-2", "2026-05-31", SituacaoDoFato.VIGENTE, true);
        fato(TipoDeFato.MUDANCA_TATICA, null, "time mais ofensivo", "2026-05-31");

        Metrica<Formacoes> m = calcular(5).formacoes();

        assertThat(m.valor().maisUsada()).isEqualTo(new FormacaoCitada("4-3-3", 2, List.of(a.id(), c.id())));
        assertThat(m.valor().variacoes()).containsExactly(new FormacaoCitada("3-5-2", 1, List.of(b.id())));
        assertThat(m.origens()).containsExactly(Origem.fato(a.id()), Origem.fato(c.id()), Origem.fato(b.id()));
    }

    @Test
    void no_empate_de_citacoes_vale_a_formacao_citada_por_ultimo() {
        fato(TipoDeFato.PROVAVEL_ESCALACAO, null, "3-5-2", "2026-05-20");
        fato(TipoDeFato.PROVAVEL_ESCALACAO, null, "4-2-3-1", "2026-05-28");
        assertThat(calcular(5).formacoes().valor().maisUsada().formacao()).isEqualTo("4-2-3-1");
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            nullValues = "nada",
            value = {
                "deve manter o 4-3-3|4-3-3",
                "no 4-2-3-1 de sempre|4-2-3-1",
                "esquema 3 - 4 - 3|3-4-3",
                "venceu por 2-1|nada",
                "jogo em 10-12-2026|nada",
                "1-2-3 testando|nada",
            })
    void le_a_formacao_do_texto(String texto, String esperado) {
        assertThat(CalculoDoDossie.formacao(texto)).isEqualTo(esperado);
    }

    @Test
    void situacao_do_jogador_vem_do_fato_mais_recente_que_vale() {
        fato(TipoDeFato.LESAO_INFORMADA, "Rafael Souza", null, "2026-05-20");
        FatoVerificado retorno = fato(
                TipoDeFato.RETORNO,
                "Rafael Souza",
                null,
                "2026-05-28",
                SituacaoDoFato.VIGENTE,
                false,
                NivelDeConfianca.OFICIAL);
        FatoVerificado suspensao = fato(
                TipoDeFato.SUSPENSAO,
                "Bruno Lima",
                null,
                "2026-05-27",
                SituacaoDoFato.VIGENTE,
                false,
                NivelDeConfianca.CONFIRMADO_POR_VARIAS);
        FatoVerificado lesaoDoCaio =
                fato(TipoDeFato.LESAO_INFORMADA, "Caio", null, "2026-05-26", SituacaoDoFato.EM_CONFLITO, false);
        FatoVerificado retornoDoCaio =
                fato(TipoDeFato.RETORNO, "Caio", null, "2026-05-27", SituacaoDoFato.EM_CONFLITO, false);
        fato(TipoDeFato.LESAO_INFORMADA, "Davi", null, "2026-05-27", SituacaoDoFato.VIGENTE, true);
        fato(TipoDeFato.LESAO_INFORMADA, "Edu", null, "2026-05-27", SituacaoDoFato.CONTESTADO, false);

        List<JogadorDoAdversario> jogadores = calcular(5).jogadores();

        assertThat(jogadores)
                .extracting(JogadorDoAdversario::nome)
                .containsExactly("Bruno Lima", "Caio", "Edu", "Rafael Souza");
        assertThat(jogadores.get(0).status().valor())
                .isEqualTo(new StatusDoJogador(SituacaoDoJogador.SUSPENSO, SeloDoRelatorio.IMPRENSA));
        assertThat(jogadores.get(0).status().origens()).containsExactly(Origem.fato(suspensao.id()));
        assertThat(jogadores.get(1).status().valor())
                .isEqualTo(new StatusDoJogador(SituacaoDoJogador.INCERTO, SeloDoRelatorio.NAO_CONFIRMADO));
        assertThat(jogadores.get(1).status().origens())
                .containsExactly(Origem.fato(retornoDoCaio.id()), Origem.fato(lesaoDoCaio.id()));
        assertThat(jogadores.get(2).status().temDado())
                .as("só fato contestado: sem dado")
                .isFalse();
        assertThat(jogadores.get(3).status().valor())
                .isEqualTo(new StatusDoJogador(SituacaoDoJogador.DISPONIVEL, SeloDoRelatorio.CONFIRMADO_OFICIAL));
        assertThat(jogadores.get(3).status().origens()).containsExactly(Origem.fato(retorno.id()));
    }

    @Test
    void jogador_com_poucos_dados_tem_so_a_situacao_e_o_resto_sem_dado() {
        fato(TipoDeFato.LESAO_INFORMADA, "Rafael Souza", null, "2026-05-20");
        JogadorDoAdversario j = calcular(5).jogadores().getFirst();

        assertThat(j.status().valor())
                .isEqualTo(new StatusDoJogador(SituacaoDoJogador.LESIONADO, SeloDoRelatorio.NAO_CONFIRMADO));
        assertThat(j.minutos().semDado()).isEqualTo(CalculoDoDossie.SEM_MINUTOS);
        assertThat(j.participacoesEmGol().semDado()).isEqualTo(CalculoDoDossie.SEM_GOLS);
        assertThat(j.cartoes().semDado()).isEqualTo(CalculoDoDossie.SEM_CARTOES);
        assertThat(j.formaRecente().semDado()).isEqualTo(CalculoDoDossie.SEM_FORMA);
        assertThat(List.of(j.minutos(), j.cartoes()))
                .allSatisfy(m -> assertThat(m.valor()).isNull());
    }

    @Test
    void o_mesmo_conjunto_da_sempre_o_mesmo_dossie() {
        jogosDoAdversario();
        fato(TipoDeFato.PROVAVEL_ESCALACAO, null, "4-3-3", "2026-05-20");
        fato(TipoDeFato.LESAO_INFORMADA, "Rafael Souza", null, "2026-05-20");
        assertThat(calcular(5)).isEqualTo(calcular(5));
    }

    /**
     * Pênaltis calculados à mão:
     *
     * <pre>
     *   p1 01/05  Renato Costa  30'  convertido  (duas fontes: um lance só)
     *   p3 10/05  Diego Lima    50'  perdido
     *   p4 15/05  Renato Costa  80'  convertido
     *   p6 25/05  Diego Lima    10'  convertido
     * </pre>
     *
     * Total: 4 cobranças, 3 convertidas. Renato e Diego empatam em 2 cobranças; Diego cobrou por último
     * (25/05), então é o principal. Fora: cobrança depois da data, fato substituído, contestado, em
     * conflito, de fonte desativada e de partida fora do dossiê.
     */
    @Test
    void penaltis_batem_com_o_calculo_a_mao() {
        jogosDoAdversario();
        FatoVerificado r1 = penalti(p1, "Renato Costa", 30, true);
        FatoVerificado r1OutraFonte = penalti(p1, "renato costa", 30, true);
        FatoVerificado d3 = penalti(p3, "Diego Lima", 50, false);
        FatoVerificado r4 = penalti(p4, "Renato Costa", 80, true);
        FatoVerificado d6 = penalti(p6, "Diego Lima", 10, true);
        Partida depois = encerrada("2026-06-06", ADV, UUID.randomUUID(), 1, 0);
        penalti(depois, "Renato Costa", 20, true);
        penalti(p5, "Renato Costa", 5, true, SituacaoDoFato.SUBSTITUIDO, false);
        penalti(p5, "Renato Costa", 15, false, SituacaoDoFato.CONTESTADO, false);
        penalti(p5, "Renato Costa", 25, false, SituacaoDoFato.EM_CONFLITO, false);
        penalti(p5, "Renato Costa", 35, true, SituacaoDoFato.VIGENTE, true);
        penalti(partida(OUTRA_COMPETICAO, "2026-05-27", ADV, UUID.randomUUID(), 4, 0), "Renato Costa", 40, true);

        Metrica<BolaParada.Penaltis> m = calcular(5).bolaParada().penaltis();

        assertThat(m.valor().cobrancas()).isEqualTo(4);
        assertThat(m.valor().convertidas()).isEqualTo(3);
        assertThat(m.valor().cobradores())
                .extracting(
                        BolaParada.CobradorDePenalti::nome,
                        BolaParada.CobradorDePenalti::cobrancas,
                        BolaParada.CobradorDePenalti::convertidas)
                .containsExactly(tuple("Diego Lima", 2, 1), tuple("Renato Costa", 2, 2));
        assertThat(m.valor().principal().fatos()).containsExactly(d6.id(), d3.id());
        assertThat(m.valor().alternativos().getFirst().fatos())
                .containsExactlyInAnyOrder(r4.id(), r1.id(), r1OutraFonte.id());
        assertThat(m.origens())
                .startsWith(
                        Origem.partida(p6.id()),
                        Origem.partida(p4.id()),
                        Origem.partida(p3.id()),
                        Origem.partida(p1.id()))
                .contains(Origem.fato(r1OutraFonte.id()))
                .hasSize(4 + 5);
    }

    @Test
    void amostra_pequena_de_penaltis_e_sem_dado_e_falta_e_escanteio_sao_sempre_sem_dado() {
        jogosDoAdversario();
        penalti(p1, "Renato Costa", 30, true);
        penalti(p3, "Diego Lima", 50, false);

        BolaParada b = calcular(5, 3).bolaParada();

        assertThat(b.penaltis().valor()).isNull();
        assertThat(b.penaltis().semDado())
                .isEqualTo(
                        "Só 2 cobranças de pênalti do adversário nas fontes do clube; o relatório mostra a partir de 3");
        assertThat(b.faltas().semDado()).isEqualTo(BolaParada.SEM_FALTAS);
        assertThat(b.escanteios().semDado()).isEqualTo(BolaParada.SEM_ESCANTEIOS);
        assertThat(calcular(5, 2).bolaParada().penaltis().valor().cobrancas()).isEqualTo(2);
    }

    @Test
    void sem_cobranca_registrada_os_penaltis_sao_sem_dado_e_nunca_zero() {
        jogosDoAdversario();

        Metrica<BolaParada.Penaltis> m = calcular(5).bolaParada().penaltis();

        assertThat(m.valor()).isNull();
        assertThat(m.semDado()).isEqualTo(BolaParada.SEM_PENALTIS);
        assertThat(m.origens()).isEmpty();
    }

    @Test
    void dossie_gravado_antes_da_bola_parada_le_como_sem_dado() {
        jogosDoAdversario();
        DossieDoAdversario d = calcular(5);
        DossieDoAdversario antigo = new DossieDoAdversario(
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
                null);

        assertThat(List.of(antigo.bolaParada().penaltis(), antigo.bolaParada().faltas()))
                .allSatisfy(m -> assertThat(m.semDado()).isEqualTo(BolaParada.DOSSIE_ANTERIOR));
    }

    private FatoVerificado penalti(Partida p, String atleta, int minuto, boolean convertido) {
        return penalti(p, atleta, minuto, convertido, SituacaoDoFato.VIGENTE, false);
    }

    private FatoVerificado penalti(
            Partida p, String atleta, int minuto, boolean convertido, SituacaoDoFato situacao, boolean reavaliar) {
        Map<String, String> v = new HashMap<>();
        v.put("atleta", atleta);
        v.put("time", "Adversário");
        v.put("resultado", convertido ? "CONVERTIDO" : "PERDIDO");
        v.put("minuto", String.valueOf(minuto));
        Instant registrado = Instant.parse("2026-05-31T12:00:00Z");
        FatoVerificado f = new FatoVerificado(
                UUID.randomUUID(),
                TipoDeFato.PENALTI,
                "penalti-" + UUID.randomUUID(),
                v,
                "Pênalti",
                NivelDeConfianca.OFICIAL,
                new OrigemDoFato(
                        UUID.randomUUID(), "API", TipoDeFonte.API_ESPORTIVA, UUID.randomUUID(), null, registrado),
                p.id(),
                null,
                List.of(ADV),
                List.of("Adversário"),
                registrado,
                registrado,
                situacao,
                1,
                new BigDecimal("0.80"),
                reavaliar);
        fatos.add(f);
        return f;
    }

    private DossieDoAdversario calcular(int jogosNaForma, int minimoDePenaltis) {
        if (!partidas.contains(referencia)) {
            partidas.add(referencia);
        }
        return new CalculoDoDossie(jogosNaForma, minimoDePenaltis)
                .calcular(new CalculoDoDossie.Entrada(
                        referencia,
                        ADV,
                        "Adversário",
                        List.copyOf(partidas),
                        fatosDoResultado,
                        List.copyOf(fatos),
                        nomes));
    }

    private DossieDoAdversario calcular(int jogosNaForma) {
        if (!partidas.contains(referencia)) {
            partidas.add(referencia);
        }
        return new CalculoDoDossie(jogosNaForma)
                .calcular(new CalculoDoDossie.Entrada(
                        referencia,
                        ADV,
                        "Adversário",
                        List.copyOf(partidas),
                        fatosDoResultado,
                        List.copyOf(fatos),
                        nomes));
    }

    private Partida encerrada(String dia, UUID mandante, UUID visitante, int gm, int gv) {
        Partida p = partida(COMPETICAO, dia, mandante, visitante, gm, gv);
        partidas.add(p);
        return p;
    }

    private static Partida partida(UUID competicao, String dia, UUID mandante, UUID visitante, Integer gm, Integer gv) {
        return new Partida(
                UUID.randomUUID(),
                CLUBE,
                competicao,
                UUID.randomUUID(),
                Instant.parse(dia + "T22:00:00Z"),
                mandante,
                visitante,
                gm == null ? SituacaoPartida.AGENDADA : SituacaoPartida.ENCERRADA,
                gm == null ? null : new Placar(gm, gv),
                gm != null,
                false);
    }

    private FatoVerificado fato(TipoDeFato tipo, String atleta, String valor, String dia) {
        return fato(tipo, atleta, valor, dia, SituacaoDoFato.VIGENTE, false);
    }

    private FatoVerificado fato(
            TipoDeFato tipo, String atleta, String valor, String dia, SituacaoDoFato situacao, boolean reavaliar) {
        return fato(tipo, atleta, valor, dia, situacao, reavaliar, NivelDeConfianca.RUMOR);
    }

    private FatoVerificado fato(
            TipoDeFato tipo,
            String atleta,
            String valor,
            String dia,
            SituacaoDoFato situacao,
            boolean reavaliar,
            NivelDeConfianca confianca) {
        Map<String, String> v = new HashMap<>();
        v.put("atleta", atleta);
        v.put("time", "Adversário");
        v.put("valor", valor);
        v.put("publicadoEm", dia + "T12:00:00Z");
        Instant registrado = Instant.parse("2026-05-31T12:00:00Z");
        FatoVerificado f = new FatoVerificado(
                UUID.randomUUID(),
                tipo,
                "chave-" + UUID.randomUUID(),
                v,
                "descrição",
                confianca,
                new OrigemDoFato(
                        UUID.randomUUID(), "Jornal", TipoDeFonte.IMPRENSA, UUID.randomUUID(), null, registrado),
                null,
                null,
                List.of(ADV),
                List.of("Adversário"),
                registrado,
                registrado,
                situacao,
                1,
                new BigDecimal("0.40"),
                reavaliar);
        fatos.add(f);
        return f;
    }

    private static BigDecimal dec(String s) {
        return new BigDecimal(s);
    }
}
