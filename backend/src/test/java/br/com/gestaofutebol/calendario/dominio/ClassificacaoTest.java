package br.com.gestaofutebol.calendario.dominio;

import static br.com.gestaofutebol.calendario.dominio.CriterioDeDesempate.CONFRONTO_DIRETO;
import static br.com.gestaofutebol.calendario.dominio.CriterioDeDesempate.GOLS_PRO;
import static br.com.gestaofutebol.calendario.dominio.CriterioDeDesempate.MENOS_GOLS_CONTRA;
import static br.com.gestaofutebol.calendario.dominio.CriterioDeDesempate.SALDO_DE_GOLS;
import static br.com.gestaofutebol.calendario.dominio.CriterioDeDesempate.VITORIAS;
import static br.com.gestaofutebol.calendario.dominio.CriterioDeDesempate.VITORIAS_COMO_VISITANTE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.gestaofutebol.calendario.dominio.Classificacao.Jogo;
import br.com.gestaofutebol.calendario.dominio.Classificacao.Linha;
import br.com.gestaofutebol.calendario.dominio.Classificacao.Mando;
import br.com.gestaofutebol.calendario.dominio.Classificacao.Resultado;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class ClassificacaoTest {

    private static final List<CriterioDeDesempate> PADRAO =
            List.of(VITORIAS, SALDO_DE_GOLS, GOLS_PRO, CONFRONTO_DIRETO);
    private final Classificacao classificacao = new Classificacao(new Classificacao.Pontuacao(3, 1));

    /** Times com nome, para montar cenários pequenos. */
    private final Map<String, UUID> ids = new LinkedHashMap<>();

    private final List<Jogo> jogos = new ArrayList<>();
    private Instant quando = Instant.parse("2026-05-01T19:00:00Z");

    private UUID time(String nome) {
        return ids.computeIfAbsent(nome, n -> UUID.randomUUID());
    }

    private void jogo(int rodada, String mandante, int gm, int gv, String visitante) {
        quando = quando.plus(1, ChronoUnit.DAYS);
        jogos.add(new Jogo(UUID.randomUUID(), rodada, quando, time(mandante), time(visitante), gm, gv));
    }

    private List<Linha> tabela(Mando mando, Optional<Integer> ateRodada, List<CriterioDeDesempate> criterios) {
        Map<UUID, String> nomes =
                ids.entrySet().stream().collect(Collectors.toMap(Map.Entry::getValue, Map.Entry::getKey));
        return classificacao.calcular(ids.values(), jogos, mando, ateRodada, criterios, nomes);
    }

    private List<String> ordem(List<Linha> linhas) {
        Map<UUID, String> nomes =
                ids.entrySet().stream().collect(Collectors.toMap(Map.Entry::getValue, Map.Entry::getKey));
        return linhas.stream().map(l -> nomes.get(l.timeId())).toList();
    }

    private void carregarCampeonatoCurto(CampeonatoCurto c) {
        c.times().forEach(this::time);
        c.jogos()
                .forEach(j -> jogos.add(new Jogo(
                        UUID.randomUUID(),
                        j.rodada(),
                        j.dataHora(),
                        time(j.mandante()),
                        time(j.visitante()),
                        j.golsMandante(),
                        j.golsVisitante())));
    }

    @Test
    void vitoriaEmpateEDerrotaComSaldo() {
        jogo(1, "A", 3, 1, "B");
        jogo(1, "C", 0, 0, "D");
        List<Linha> t = tabela(Mando.GERAL, Optional.empty(), PADRAO);
        assertThat(ordem(t)).containsExactly("A", "C", "D", "B");
        Linha a = t.getFirst();
        assertThat(List.of(a.posicao(), a.pontos(), a.jogos(), a.vitorias(), a.golsPro(), a.golsContra(), a.saldo()))
                .containsExactly(1, 3, 1, 1, 3, 1, 2);
        Linha b = t.getLast();
        assertThat(List.of(b.pontos(), b.derrotas(), b.saldo())).containsExactly(0, 1, -2);
        assertThat(t.get(1).empates()).isEqualTo(1);
        assertThat(t.get(1).ultimos()).containsExactly(Resultado.EMPATE);
    }

    @Test
    void timeSemJogoApareceZerado() {
        time("Sem jogo");
        jogo(1, "A", 1, 0, "B");
        List<Linha> t = tabela(Mando.GERAL, Optional.empty(), PADRAO);
        assertThat(ordem(t)).containsExactly("A", "Sem jogo", "B");
        assertThat(t.get(1).jogos()).isZero();
        assertThat(t.get(1).ultimos()).isEmpty();
    }

    @Test
    void campeonatoCurtoCompletoBateComATabelaConhecida() {
        CampeonatoCurto c = CampeonatoCurto.ler();
        carregarCampeonatoCurto(c);
        List<Linha> t = tabela(Mando.GERAL, Optional.empty(), PADRAO);
        assertThat(ordem(t)).containsExactlyElementsOf(c.ordem("geral"));
        for (int i = 0; i < t.size(); i++) {
            JsonNode e = c.esperado().path("geral").get(i);
            Linha l = t.get(i);
            assertThat(List.of(
                            l.posicao(),
                            l.pontos(),
                            l.jogos(),
                            l.vitorias(),
                            l.empates(),
                            l.derrotas(),
                            l.golsPro(),
                            l.golsContra()))
                    .as(e.path("time").asString())
                    .containsExactly(
                            i + 1,
                            e.path("pontos").asInt(),
                            e.path("jogos").asInt(),
                            e.path("vitorias").asInt(),
                            e.path("empates").asInt(),
                            e.path("derrotas").asInt(),
                            e.path("golsPro").asInt(),
                            e.path("golsContra").asInt());
            assertThat(l.ultimos().stream()
                            .map(r -> r.name().substring(0, 1)) // V, E ou D
                            .collect(Collectors.joining()))
                    .isEqualTo(e.path("ultimos").asString());
        }
    }

    @Test
    void mudarAOrdemDosCriteriosMudaAOrdemDaTabela() {
        CampeonatoCurto c = CampeonatoCurto.ler();
        carregarCampeonatoCurto(c);
        List<CriterioDeDesempate> confrontoPrimeiro = List.of(CONFRONTO_DIRETO, VITORIAS, SALDO_DE_GOLS, GOLS_PRO);
        assertThat(ordem(tabela(Mando.GERAL, Optional.empty(), confrontoPrimeiro)))
                .containsExactlyElementsOf(c.ordem("confrontoDiretoPrimeiro"));
    }

    @Test
    void mandanteVisitanteERodadaRecalculam() {
        CampeonatoCurto c = CampeonatoCurto.ler();
        carregarCampeonatoCurto(c);
        for (var visao : List.of("mandante", "visitante", "ateRodada2")) {
            List<Linha> t = switch (visao) {
                case "mandante" -> tabela(Mando.MANDANTE, Optional.empty(), PADRAO);
                case "visitante" -> tabela(Mando.VISITANTE, Optional.empty(), PADRAO);
                default -> tabela(Mando.GERAL, Optional.of(2), PADRAO);
            };
            assertThat(ordem(t)).as(visao).containsExactlyElementsOf(c.ordem(visao));
            assertThat(t.stream().map(Linha::pontos).toList()).as(visao).containsExactlyElementsOf(c.pontos(visao));
        }
    }

    @Test
    void empateEntreDoisTimesResolvidoPeloPrimeiroCriterioQueDiferencia() {
        // A e B: 3 pontos, 1 vitória; saldo igual (+1); A fez mais gols.
        jogo(1, "A", 3, 2, "C");
        jogo(1, "B", 1, 0, "D");
        jogo(2, "C", 1, 0, "D");
        assertThat(ordem(tabela(Mando.GERAL, Optional.empty(), List.of(VITORIAS, SALDO_DE_GOLS, GOLS_PRO))))
                .startsWith("A", "B");
        // Menos gols sofridos inverte: B não sofreu gol.
        assertThat(ordem(tabela(Mando.GERAL, Optional.empty(), List.of(MENOS_GOLS_CONTRA))))
                .startsWith("B", "A");
    }

    @Test
    void empateTriploUsaConfrontoDiretoSoEntreOsEmpatados() {
        // X, Y e Z com 6 pontos. Entre eles: X venceu Y duas vezes, Y venceu Z, Z venceu X.
        // Confronto direto: X 6, Y 3, Z 3; Y e Z seguem empatados e vão ao critério seguinte.
        jogo(1, "X", 1, 0, "Y");
        jogo(2, "Y", 0, 1, "X");
        jogo(3, "Y", 2, 0, "Z");
        jogo(4, "Z", 1, 0, "X");
        jogo(5, "W", 0, 1, "Z");
        jogo(6, "W", 1, 0, "Y");
        jogo(7, "Y", 3, 0, "W");
        // X: 2V (6). Y: 2V (6). Z: 2V (6). W: 1V (3).
        List<Linha> t = tabela(Mando.GERAL, Optional.empty(), List.of(CONFRONTO_DIRETO, SALDO_DE_GOLS));
        assertThat(t.stream().limit(3).map(Linha::pontos)).containsOnly(6);
        // Y saldo: 0-1, 0-1, 2-0, 0-1, 3-0 => 5-3 = +2. Z saldo: 0-2, 1-0, 1-0 => 2-2 = 0.
        assertThat(ordem(t)).containsExactly("X", "Y", "Z", "W");
    }

    @Test
    void semCriterioQueDesempateAOrdemEPorNome() {
        jogo(1, "Bravo", 1, 1, "Alfa");
        assertThat(ordem(tabela(Mando.GERAL, Optional.empty(), List.of(VITORIAS, VITORIAS_COMO_VISITANTE))))
                .containsExactly("Alfa", "Bravo");
    }

    @Test
    void regrasRecusamCriterioRepetidoEZonasSobrepostas() {
        UUID clube = UUID.randomUUID();
        UUID competicao = UUID.randomUUID();
        assertThatThrownBy(() -> new RegrasDaClassificacao(clube, competicao, List.of(VITORIAS, VITORIAS), List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RegrasDaClassificacao(
                        clube,
                        competicao,
                        PADRAO,
                        List.of(
                                new ZonaDaTabela(1, 4, "Libertadores", CorDaZona.PRINCIPAL),
                                new ZonaDaTabela(4, 6, "Pré-Libertadores", CorDaZona.SECUNDARIA))))
                .hasMessageContaining("posições em comum");
        assertThatThrownBy(() -> new ZonaDaTabela(5, 3, "Inválida", CorDaZona.PERIGO))
                .isInstanceOf(IllegalArgumentException.class);
        RegrasDaClassificacao ok = new RegrasDaClassificacao(
                clube,
                competicao,
                PADRAO,
                List.of(
                        new ZonaDaTabela(17, 20, "Rebaixamento", CorDaZona.PERIGO),
                        new ZonaDaTabela(1, 4, "Libertadores", CorDaZona.PRINCIPAL)));
        assertThat(ok.zonas()).extracting(ZonaDaTabela::nome).containsExactly("Libertadores", "Rebaixamento");
    }
}
