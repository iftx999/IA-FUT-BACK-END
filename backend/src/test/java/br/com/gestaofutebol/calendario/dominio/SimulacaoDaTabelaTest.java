package br.com.gestaofutebol.calendario.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.gestaofutebol.calendario.dominio.Classificacao.Jogo;
import br.com.gestaofutebol.calendario.dominio.Classificacao.Linha;
import br.com.gestaofutebol.calendario.dominio.Classificacao.Mando;
import br.com.gestaofutebol.calendario.dominio.Classificacao.Pontuacao;
import br.com.gestaofutebol.calendario.dominio.Classificacao.Resultado;
import br.com.gestaofutebol.calendario.dominio.FaixaDePosicoes.Metodo;
import br.com.gestaofutebol.calendario.dominio.FaixaDePosicoes.Situacao;
import br.com.gestaofutebol.calendario.dominio.SimulacaoDaTabela.JogoRestante;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** T033: campeonatos curtos resolvidos à mão e conferência por força bruta. */
class SimulacaoDaTabelaTest {

    private static final Pontuacao PONTOS = new Pontuacao(3, 1);
    private static final List<CriterioDeDesempate> PADRAO = List.of(
            CriterioDeDesempate.VITORIAS,
            CriterioDeDesempate.SALDO_DE_GOLS,
            CriterioDeDesempate.GOLS_PRO,
            CriterioDeDesempate.CONFRONTO_DIRETO);
    private static final List<CriterioDeDesempate> CONFRONTO_PRIMEIRO =
            List.of(CriterioDeDesempate.CONFRONTO_DIRETO, CriterioDeDesempate.SALDO_DE_GOLS);

    private final Map<String, UUID> times = new HashMap<>();
    private final List<Jogo> encerrados = new ArrayList<>();
    private final List<JogoRestante> restantes = new ArrayList<>();

    private UUID time(String nome) {
        return times.computeIfAbsent(nome, n -> UUID.nameUUIDFromBytes(n.getBytes()));
    }

    private void jogo(String mandante, int gm, int gv, String visitante) {
        encerrados.add(new Jogo(UUID.randomUUID(), 1, Instant.EPOCH, time(mandante), time(visitante), gm, gv));
    }

    private JogoRestante falta(String mandante, String visitante) {
        JogoRestante j = new JogoRestante(UUID.randomUUID(), 9, Instant.EPOCH, time(mandante), time(visitante));
        restantes.add(j);
        return j;
    }

    private SimulacaoDaTabela simular(String clube, List<CriterioDeDesempate> criterios) {
        return new SimulacaoDaTabela(time(clube), times.values(), encerrados, restantes, PONTOS, criterios, 20_000);
    }

    /** A 6 pontos (saldo +6), B 3 (+1), C e D 1 (-4 e -3) · faltam A x B e C x D. */
    private void ultimaRodada() {
        jogo("A", 3, 0, "C");
        jogo("A", 3, 0, "D");
        jogo("B", 1, 0, "C");
        jogo("C", 0, 0, "D");
        falta("A", "B");
        falta("C", "D");
    }

    @Test
    void ultimaRodadaResolvidaAMao() {
        ultimaRodada();
        // A: se perder de B, empata em 6 pontos e 2 vitórias; o saldo decide e o placar é livre.
        FaixaDePosicoes a = simular("A", PADRAO).faixa(Map.of());
        assertThat(a.melhorEncontrada()).isEqualTo(1);
        assertThat(a.piorEncontrada()).isEqualTo(2);
        assertThat(a.exata()).isTrue();
        assertThat(a.terminarAte(1)).isEqualTo(Situacao.POSSIVEL);
        assertThat(a.terminarAte(2)).isEqualTo(Situacao.GARANTIDO);

        // D: no máximo 4 pontos; B tem 3. Pode chegar a 2º (vencendo, com derrota de B), nunca a 1º.
        FaixaDePosicoes d = simular("D", PADRAO).faixa(Map.of());
        assertThat(d.terminarAte(1)).isEqualTo(Situacao.IMPOSSIVEL);
        assertThat(d.terminarAte(2)).isEqualTo(Situacao.POSSIVEL);
        assertThat(d.terminarAte(3)).isEqualTo(Situacao.POSSIVEL);
        assertThat(d.terminarAte(4)).isEqualTo(Situacao.GARANTIDO);
    }

    @Test
    void mudarOCriterioDeDesempateMudaOCenario() {
        ultimaRodada();
        JogoRestante aXb = restantes.getFirst();
        // B venceu A e os dois têm 6 pontos. Pelo confronto direto, B fica sempre na frente.
        Map<UUID, Resultado> derrota = Map.of(aXb.partidaId(), Resultado.DERROTA);
        assertThat(simular("A", CONFRONTO_PRIMEIRO).faixa(derrota).terminarAte(1))
                .isEqualTo(Situacao.IMPOSSIVEL);
        // Por menos gols sofridos e saldo, depende do placar.
        assertThat(simular("A", PADRAO).faixa(derrota).terminarAte(1)).isEqualTo(Situacao.POSSIVEL);
    }

    @Test
    void pontosQueGarantemEQueEliminam() {
        ultimaRodada();
        var a = simular("A", PADRAO).pontosPara(List.of(1, 2));
        // Com 7 (empate) A não pode mais ser alcançado; com 6 depende do saldo.
        assertThat(a.get(1).garantemAPartirDe()).contains(7);
        assertThat(a.get(1).semChanceAbaixoDe()).isEmpty();
        assertThat(a.get(2).garantemAPartirDe()).contains(6);
        var d = simular("D", PADRAO).pontosPara(List.of(1, 2));
        assertThat(d.get(1).garantemAPartirDe()).isEmpty();
        // D só passa de B (3 pontos) com a vitória: total 4.
        assertThat(d.get(2).semChanceAbaixoDe()).contains(4);
        assertThat(d.get(2).garantemAPartirDe()).isEmpty();
    }

    @Test
    void campeonatoEncerradoBateComATabela() {
        CampeonatoCurto c = CampeonatoCurto.ler();
        c.jogos().forEach(j -> jogo(j.mandante(), j.golsMandante(), j.golsVisitante(), j.visitante()));
        List<String> ordem = c.ordem("geral");
        for (int i = 0; i < ordem.size(); i++) {
            FaixaDePosicoes f = simular(ordem.get(i), PADRAO).faixa(Map.of());
            assertThat(f.exata()).isTrue();
            assertThat(f.melhorEncontrada()).isEqualTo(i + 1);
            assertThat(f.piorEncontrada()).isEqualTo(i + 1);
        }
        ordem = c.ordem("confrontoDiretoPrimeiro");
        assertThat(simular(ordem.getFirst(), CONFRONTO_PRIMEIRO).faixa(Map.of()).terminarAte(1))
                .isEqualTo(Situacao.GARANTIDO);
    }

    @Test
    void empateTotalNaoGaranteNemElimina() {
        jogo("A", 1, 1, "B");
        FaixaDePosicoes f = simular("A", PADRAO).faixa(Map.of());
        assertThat(f.terminarAte(1)).isEqualTo(Situacao.POSSIVEL);
    }

    @Test
    void buscaInterrompidaNuncaAfirma() {
        List<String> nomes = List.of("A", "B", "C", "D", "E", "F", "G", "H");
        for (String m : nomes) {
            for (String v : nomes) {
                if (!m.equals(v)) {
                    falta(m, v);
                }
            }
        }
        jogo("B", 1, 0, "A");
        SimulacaoDaTabela s =
                new SimulacaoDaTabela(time("A"), times.values(), encerrados, restantes, PONTOS, PADRAO, 1);
        FaixaDePosicoes f = s.faixa(Map.of());
        assertThat(f.terminarAte(8)).isEqualTo(Situacao.GARANTIDO);
        assertThat(f.terminarAte(4)).isNotIn(Situacao.GARANTIDO, Situacao.IMPOSSIVEL);
        assertThat(new FaixaDePosicoes(1, 3, 5, 8, Metodo.BUSCA_INTERROMPIDA).terminarAte(2))
                .isEqualTo(Situacao.INDEFINIDO);
    }

    @Test
    void timeForaDaCompeticao() {
        jogo("A", 1, 0, "B");
        assertThatThrownBy(() -> new SimulacaoDaTabela(
                        UUID.randomUUID(), times.values(), encerrados, restantes, PONTOS, PADRAO, 10))
                .isInstanceOf(IllegalArgumentException.class);
    }

    /** Todos os resultados possíveis, um a um, contra o motor. Critérios que só dependem de resultado. */
    @Test
    void forcaBrutaDaAMesmaRespostaSemCriterioDeGols() {
        List<List<CriterioDeDesempate>> ordens = List.of(
                List.of(CriterioDeDesempate.VITORIAS, CriterioDeDesempate.CONFRONTO_DIRETO),
                List.of(CriterioDeDesempate.CONFRONTO_DIRETO, CriterioDeDesempate.VITORIAS_COMO_VISITANTE),
                List.of(CriterioDeDesempate.VITORIAS),
                List.of());
        Random sorte = new Random(33);
        for (int rodada = 0; rodada < 120; rodada++) {
            sortear(sorte, 4 + sorte.nextInt(2), 6);
            List<CriterioDeDesempate> criterios = ordens.get(rodada % ordens.size());
            int[] esperado = forcaBruta(criterios, List.of(new int[] {1, 0}));
            FaixaDePosicoes f = simular("T0", criterios).faixa(Map.of());
            assertThat(f.exata()).as("caso %s", rodada).isTrue();
            assertThat(new int[] {f.melhorEncontrada(), f.piorEncontrada()})
                    .as("caso %s", rodada)
                    .containsExactly(esperado);
        }
    }

    /** Com saldo e gols, a força bruta usa alguns placares: o que ela achar tem de caber no que foi provado. */
    @Test
    void placaresDeVerdadeNuncaContradizemOMotor() {
        Random sorte = new Random(7);
        int exatas = 0;
        for (int rodada = 0; rodada < 80; rodada++) {
            sortear(sorte, 4, 4);
            List<CriterioDeDesempate> criterios = new ArrayList<>(List.of(CriterioDeDesempate.values()));
            java.util.Collections.shuffle(criterios, sorte);
            int[] achado = forcaBruta(criterios, List.of(new int[] {1, 0}, new int[] {40, 0}, new int[] {41, 40}));
            FaixaDePosicoes f = simular("T0", criterios).faixa(Map.of());
            assertThat(f.melhorEncontrada()).as("caso %s", rodada).isLessThanOrEqualTo(achado[0]);
            assertThat(f.piorEncontrada()).as("caso %s", rodada).isGreaterThanOrEqualTo(achado[1]);
            exatas += f.exata() ? 1 : 0;
        }
        assertThat(exatas).isGreaterThan(70);
    }

    /** Pontos garantidos e eliminatórios, conferidos em cada combinação de resultados. */
    @Test
    void pontosNuncaPrometemDemais() {
        Random sorte = new Random(5);
        List<CriterioDeDesempate> criterios = List.of(CriterioDeDesempate.VITORIAS);
        for (int rodada = 0; rodada < 40; rodada++) {
            sortear(sorte, 4, 6);
            var pontos = simular("T0", criterios).pontosPara(List.of(1, 2, 3));
            paraCada(
                    criterios,
                    List.of(new int[] {1, 0}),
                    (linha, pior) -> pontos.forEach((limite, p) -> {
                        if (p.garantemAPartirDe()
                                .filter(g -> linha.pontos() >= g)
                                .isPresent()) {
                            assertThat(linha.posicao()).isLessThanOrEqualTo(limite);
                        }
                        if (p.semChanceAbaixoDe()
                                .filter(m -> linha.pontos() < m)
                                .isPresent()) {
                            assertThat(linha.posicao()).isGreaterThan(limite);
                        }
                    }));
        }
    }

    private void sortear(Random sorte, int quantos, int faltando) {
        times.clear();
        encerrados.clear();
        restantes.clear();
        List<int[]> pares = new ArrayList<>();
        for (int a = 0; a < quantos; a++) {
            time("T" + a);
            for (int b = 0; b < quantos; b++) {
                if (a != b) {
                    pares.add(new int[] {a, b});
                }
            }
        }
        java.util.Collections.shuffle(pares, sorte);
        for (int i = 0; i < pares.size(); i++) {
            String m = "T" + pares.get(i)[0];
            String v = "T" + pares.get(i)[1];
            if (i < faltando) {
                falta(m, v);
            } else {
                jogo(m, sorte.nextInt(3), sorte.nextInt(3), v);
            }
        }
    }

    private int[] forcaBruta(List<CriterioDeDesempate> criterios, List<int[]> placares) {
        int[] faixa = {Integer.MAX_VALUE, 0};
        paraCada(criterios, placares, (l, pior) -> {
            faixa[0] = Math.min(faixa[0], l.posicao());
            faixa[1] = Math.max(faixa[1], l.posicao());
        });
        return faixa;
    }

    /** Visita a linha do T0 em toda combinação, com o empate total a favor e contra ele. */
    private void paraCada(
            List<CriterioDeDesempate> criterios,
            List<int[]> placares,
            java.util.function.BiConsumer<Linha, Boolean> visita) {
        List<int[]> opcoes = new ArrayList<>(List.of(new int[] {0, 0}));
        for (int[] p : placares) {
            opcoes.add(p);
            opcoes.add(new int[] {p[1], p[0]});
        }
        int total = (int) Math.pow(opcoes.size(), restantes.size());
        Classificacao real = new Classificacao(PONTOS);
        for (int n = 0; n < total; n++) {
            List<Jogo> todos = new ArrayList<>(encerrados);
            int resto = n;
            for (JogoRestante j : restantes) {
                int[] p = opcoes.get(resto % opcoes.size());
                resto /= opcoes.size();
                todos.add(new Jogo(j.partidaId(), 9, Instant.EPOCH, j.mandanteId(), j.visitanteId(), p[0], p[1]));
            }
            for (boolean pior : new boolean[] {false, true}) {
                Map<UUID, String> nomes = new HashMap<>();
                times.values().forEach(t -> nomes.put(t, "m"));
                nomes.put(time("T0"), pior ? "z" : "a");
                visita.accept(
                        real.calcular(times.values(), todos, Mando.GERAL, Optional.empty(), criterios, nomes).stream()
                                .filter(l -> l.timeId().equals(time("T0")))
                                .findFirst()
                                .orElseThrow(),
                        pior);
            }
        }
    }

    /** Campeonato de 20 times, do meio ao fim: quase toda resposta sai com prova. */
    @Test
    void campeonatoDeVinteTimesRespondeComProva() {
        int indefinidas = 0;
        int total = 0;
        for (int faltamRodadas : new int[] {19, 10, 4, 2}) {
            vinteTimes(new Random(faltamRodadas), faltamRodadas);
            for (int t = 0; t < 20; t += 3) {
                SimulacaoDaTabela s = simular("T" + t, PADRAO);
                FaixaDePosicoes f = s.faixa(Map.of());
                for (int limite : new int[] {1, 4, 6, 12, 16}) {
                    total++;
                    indefinidas += f.terminarAte(limite) == Situacao.INDEFINIDO ? 1 : 0;
                }
            }
        }
        assertThat(indefinidas).isLessThanOrEqualTo(total / 20);
    }

    private void vinteTimes(Random sorte, int faltamRodadas) {
        times.clear();
        encerrados.clear();
        restantes.clear();
        int n = 20;
        for (int r = 0; r < 38; r++) {
            for (int i = 0; i < n / 2; i++) {
                int a = i == 0 ? n - 1 : (r + i) % (n - 1);
                int b = (r + n - 1 - i) % (n - 1);
                boolean inverte = r >= 19;
                int m = inverte ? b : a;
                int v = inverte ? a : b;
                if (r < 38 - faltamRodadas) {
                    // Times de número menor são mais fortes, para a tabela abrir.
                    jogo("T" + m, sorte.nextInt(2 + (n - m) / 6), sorte.nextInt(2 + (n - v) / 6), "T" + v);
                } else {
                    falta("T" + m, "T" + v);
                }
            }
        }
    }
}
