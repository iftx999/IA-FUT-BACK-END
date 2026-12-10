package br.com.gestaofutebol.importacao.adaptadores;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import br.com.gestaofutebol.importacao.dominio.DadosImportados;
import br.com.gestaofutebol.importacao.dominio.DadosImportados.Cartao;
import br.com.gestaofutebol.importacao.dominio.DadosImportados.Partida;
import br.com.gestaofutebol.importacao.dominio.DadosImportados.Situacao;
import br.com.gestaofutebol.importacao.dominio.DadosImportados.TipoDeCartao;
import br.com.gestaofutebol.importacao.dominio.DadosInvalidosException;
import br.com.gestaofutebol.ingestao.adaptadores.apifootball.ServidorDaApiFootball;
import java.io.File;
import java.net.URISyntaxException;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/** Respostas reais da API-Football: Série A 2024, com os detalhes dos 10 jogos da rodada 38. */
class LeitorApiFootballTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private final LeitorApiFootball leitor = new LeitorApiFootball(JSON);

    @Test
    void leATemporadaInteiraComOsCartoesDaRodadaEAClassificacao() {
        DadosImportados dados = leitor.ler(pacote(p -> {}));

        assertThat(dados.competicao()).isEqualTo(new DadosImportados.Competicao("71", "Serie A", 2024));
        assertThat(dados.partidas()).hasSize(380).allMatch(p -> p.situacao() == Situacao.ENCERRADA);

        Partida bahia = jogo(dados, "1180727");
        assertThat(bahia.rodada()).isEqualTo(38);
        assertThat(bahia.dataHora()).isEqualTo(Instant.parse("2024-12-08T19:00:00Z"));
        assertThat(bahia.mandante()).isEqualTo(new DadosImportados.Time("118", "Bahia"));
        assertThat(bahia.visitante().nome()).isEqualTo("Atletico Goianiense");
        assertThat(bahia.placar()).isEqualTo(new DadosImportados.Placar(2, 0));
        assertThat(bahia.cartoes()).hasSize(4).allMatch(c -> c.tipo() == TipoDeCartao.AMARELO);

        List<Cartao> daRodada =
                dados.partidas().stream().flatMap(p -> p.cartoes().stream()).toList();
        // 44 cartões na API, menos os 2 vermelhos que só repetem o segundo amarelo.
        assertThat(daRodada).hasSize(42);
        assertThat(daRodada).filteredOn(c -> c.tipo() == TipoDeCartao.VERMELHO).hasSize(3);
        assertThat(dados.partidas())
                .filteredOn(p -> p.rodada() != 38)
                .allMatch(p -> p.cartoes().isEmpty());

        Cartao dodi = cartaoDe(jogo(dados, "1180725"), "Dodi");
        assertThat(dodi.tipo()).isEqualTo(TipoDeCartao.VERMELHO);
        assertThat(dodi.minuto()).isEqualTo(79);
        assertThat(dodi.time()).isEqualTo("130");
        assertThat(dodi.atleta().id()).isEqualTo("10314");
        assertThat(dodi.id()).isEqualTo("1180725-10314-red-card-1");

        Partida juventude = jogo(dados, "1180734");
        // Cartão no banco antes do jogo: a API marca -5; fica sem minuto. Acréscimo soma ao tempo. Dois
        // amarelos (a API manda também um vermelho no mesmo minuto) ficam só os dois amarelos.
        assertThat(cartaoDe(juventude, "Marcelinho").minuto()).isNull();
        assertThat(juventude.cartoes())
                .filteredOn(c -> c.atleta().nome().equals("Alan Ruschel"))
                .extracting(Cartao::tipo, Cartao::minuto)
                .containsExactly(tuple(TipoDeCartao.AMARELO, 80), tuple(TipoDeCartao.AMARELO, 96));

        assertThat(dados.classificacao()).hasSize(20);
        assertThat(dados.classificacao().getFirst())
                .isEqualTo(new DadosImportados.LinhaDaClassificacao(
                        new DadosImportados.Time("120", "Botafogo"), 1, 79, 38));
    }

    @Test
    void penaltisDaRodadaComCobradorTimeMinutoEResultado() {
        DadosImportados dados = leitor.ler(pacote(p -> {}));

        // Na rodada 38 gravada: dois gols de pênalti; o lance do VAR (confirmado ou anulado) não é cobrança.
        assertThat(dados.partidas().stream().flatMap(p -> DadosImportados.penaltisDe(p).stream()))
                .extracting(
                        c -> c.atleta().nome(),
                        DadosImportados.Penalti::time,
                        DadosImportados.Penalti::minuto,
                        DadosImportados.Penalti::convertido)
                .containsExactlyInAnyOrder(
                        tuple("Yuri Alberto", "131", 46, true), tuple("L. Rodríguez", "118", 58, true));
        assertThat(DadosImportados.penaltisDe(jogo(dados, "1180725")).getFirst().id())
                .isEqualTo("1180725-penalti-10007-1");
        // Jogo sem detalhes no pacote: a fonte não cobriu, não "zero pênaltis".
        assertThat(dados.partidas()).filteredOn(p -> p.rodada() != 38).allMatch(p -> p.penaltis() == null);
    }

    @Test
    void escalacaoUsadaPorCadaTimeComFormacaoGradeEBanco() {
        DadosImportados dados = leitor.ler(pacote(p -> {}));

        var doJogo = DadosImportados.escalacoesDe(jogo(dados, "1180727"));
        assertThat(doJogo).extracting(DadosImportados.Escalacao::time).containsExactly("118", "144");
        var bahia = doJogo.getFirst();
        assertThat(bahia.formacao()).isEqualTo("4-2-3-1");
        assertThat(bahia.titulares()).hasSize(11);
        assertThat(bahia.titulares().get(1))
                .isEqualTo(new DadosImportados.Escalado("Gilberto", DadosImportados.PosicaoNoJogo.DEFESA, 2, 4));
        assertThat(bahia.reservas()).isNotEmpty();
        // A fonte não publicou a formação nem a grade do Atlético-GO: fica sem, não é deduzida.
        var atletico = doJogo.getLast();
        assertThat(atletico.formacao()).isNull();
        assertThat(atletico.titulares()).hasSize(11).allMatch(t -> t.linha() == null && t.coluna() == null);
        assertThat(dados.partidas()).filteredOn(p -> p.rodada() != 38).allMatch(p -> p.escalacoes() == null);
    }

    @Test
    void escalacaoSemOsOnzeTitularesNaoEEntregue() {
        DadosImportados dados = leitor.ler(pacote(p -> {
            for (JsonNode resposta : p.path("detalhes")) {
                for (JsonNode jogo : resposta.path("response")) {
                    jogo.path("lineups").forEach(e -> ((ArrayNode) e.path("startXI")).remove(0));
                }
            }
        }));
        assertThat(dados.partidas())
                .allMatch(p -> DadosImportados.escalacoesDe(p).isEmpty());
    }

    @Test
    void penaltiPerdidoContaEDisputaPorPenaltisNao() {
        DadosImportados dados = leitor.ler(pacote(p -> {
            ArrayNode eventos = (ArrayNode) eventosDe(p, 1180725L);
            ObjectNode perdido = eventos.addObject();
            perdido.putObject("time").put("elapsed", 70);
            perdido.putObject("team").put("id", 130).put("name", "Gremio");
            perdido.putObject("player").put("id", 999).put("name", "Cristaldo");
            perdido.put("type", "Goal").put("detail", "Missed Penalty");
            ObjectNode disputa = eventos.addObject();
            disputa.putObject("time").put("elapsed", 120);
            disputa.putObject("team").put("id", 130).put("name", "Gremio");
            disputa.putObject("player").put("id", 998).put("name", "Soteldo");
            disputa.put("type", "Goal").put("detail", "Penalty").put("comments", "Penalty Shootout");
        }));

        assertThat(DadosImportados.penaltisDe(jogo(dados, "1180725")))
                .extracting(c -> c.atleta().nome(), DadosImportados.Penalti::convertido)
                .containsExactly(tuple("Yuri Alberto", true), tuple("Cristaldo", false));
    }

    @Test
    void segundoAmareloEAmareloEAIdDoCartaoNaoDependeDoMinuto() {
        DadosImportados dados = leitor.ler(pacote(p -> {
            ObjectNode cartao = (ObjectNode) primeiroCartao(p);
            cartao.put("detail", "Second Yellow card");
            ((ObjectNode) cartao.path("time")).put("elapsed", 88);
        }));
        Cartao segundo = jogo(dados, "1180725").cartoes().getFirst();
        assertThat(segundo.tipo()).isEqualTo(TipoDeCartao.AMARELO);
        assertThat(segundo.minuto()).isEqualTo(88);
        assertThat(segundo.id()).endsWith("-second-yellow-card-1").doesNotContain("88");
    }

    @Test
    void jogoAgendadoNaoTemPlacarEAdiadoTambemNao() {
        DadosImportados dados = leitor.ler(pacote(p -> {
            situacao(p, 0, "NS");
            situacao(p, 1, "PST");
        }));
        assertThat(dados.partidas().get(0).situacao()).isEqualTo(Situacao.AGENDADA);
        assertThat(dados.partidas().get(0).placar()).isNull();
        assertThat(dados.partidas().get(1).situacao()).isEqualTo(Situacao.ADIADA);
        assertThat(dados.partidas().get(1).placar()).isNull();
    }

    @Test
    void situacaoDesconhecidaOuPacoteDeOutroFormatoRecusaEmVezDeAdivinhar() {
        assertThatThrownBy(() -> leitor.ler(pacote(p -> situacao(p, 0, "XYZ"))))
                .isInstanceOf(DadosInvalidosException.class)
                .hasMessageContaining("situação desconhecida \"XYZ\"");
        assertThatThrownBy(() -> leitor.ler(pacote(p -> p.put("formato", "outro"))))
                .isInstanceOf(DadosInvalidosException.class);
        assertThatThrownBy(() -> leitor.ler("não é json".getBytes())).isInstanceOf(DadosInvalidosException.class);
    }

    private static void situacao(ObjectNode pacote, int indice, String codigo) {
        JsonNode jogo = pacote.path("jogos").path("response").get(indice);
        ((ObjectNode) jogo.path("fixture").path("status")).put("short", codigo);
    }

    private static JsonNode eventosDe(ObjectNode pacote, long jogoId) {
        for (JsonNode resposta : pacote.path("detalhes")) {
            for (JsonNode jogo : resposta.path("response")) {
                if (jogo.path("fixture").path("id").asLong() == jogoId) {
                    return jogo.path("events");
                }
            }
        }
        throw new AssertionError("sem o jogo " + jogoId);
    }

    private static JsonNode primeiroCartao(ObjectNode pacote) {
        for (JsonNode resposta : pacote.path("detalhes")) {
            for (JsonNode jogo : resposta.path("response")) {
                if (jogo.path("fixture").path("id").asLong() == 1180725L) {
                    for (JsonNode e : jogo.path("events")) {
                        if ("Card".equals(e.path("type").asString())) {
                            return e;
                        }
                    }
                }
            }
        }
        throw new AssertionError("sem cartão no jogo 1180725");
    }

    private static Partida jogo(DadosImportados dados, String id) {
        return dados.partidas().stream()
                .filter(p -> p.id().equals(id))
                .findFirst()
                .orElseThrow();
    }

    private static Cartao cartaoDe(Partida p, String atleta) {
        return p.cartoes().stream()
                .filter(c -> c.atleta().nome().equals(atleta))
                .findFirst()
                .orElseThrow();
    }

    /** O pacote que o conector monta, com as respostas gravadas. */
    static byte[] pacote(Consumer<ObjectNode> ajuste) {
        ObjectNode pacote = JSON.createObjectNode();
        pacote.put("formato", "api-football/v3");
        pacote.put("liga", 71);
        pacote.put("temporada", 2024);
        pacote.put("rodada", "Regular Season - 38");
        pacote.set("jogos", JSON.readTree(ServidorDaApiFootball.recurso("serie-a-2024.json")));
        ArrayNode detalhes = pacote.putArray("detalhes");
        for (String arquivo : arquivosDeDetalhe()) {
            detalhes.add(JSON.readTree(ServidorDaApiFootball.recurso("detalhes/" + arquivo)));
        }
        pacote.set("classificacao", JSON.readTree(ServidorDaApiFootball.recurso("classificacao-serie-a-2024.json")));
        ajuste.accept(pacote);
        return JSON.writeValueAsBytes(pacote);
    }

    private static List<String> arquivosDeDetalhe() {
        try {
            File pasta =
                    new File(Objects.requireNonNull(LeitorApiFootballTest.class.getResource("/api-football/detalhes"))
                            .toURI());
            return List.of(Objects.requireNonNull(pasta.list())).stream()
                    .sorted()
                    .toList();
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }
}
