package br.com.gestaofutebol.ingestao.adaptadores.apifootball;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.gestaofutebol.ingestao.adaptadores.apifootball.ServidorDaApiFootball.Requisicao;
import br.com.gestaofutebol.ingestao.dominio.ColetaRecusadaException;
import br.com.gestaofutebol.ingestao.dominio.ContextoDeColeta;
import br.com.gestaofutebol.ingestao.dominio.DadoBruto;
import br.com.gestaofutebol.ingestao.dominio.FonteDados;
import br.com.gestaofutebol.ingestao.dominio.ModoDeUso;
import br.com.gestaofutebol.ingestao.dominio.PartidaParaColeta;
import br.com.gestaofutebol.ingestao.dominio.TipoDeFonte;
import java.math.BigDecimal;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class ConectorApiFootballTest {

    private static final ServidorDaApiFootball API = new ServidorDaApiFootball();
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String URL_DA_FONTE = "https://v3.football.api-sports.io/fixtures?league=71&season=2024";

    @AfterAll
    static void desligar() {
        API.close();
    }

    @BeforeEach
    void limpar() {
        API.limpar();
    }

    @Test
    void empacotaTemporadaDetalhesDaRodadaEClassificacaoComTresRequisicoes() {
        DadoBruto bruto = conector(true, ServidorDaApiFootball.CHAVE).buscar(contexto(URL_DA_FONTE, rodada38()));

        List<Requisicao> feitas = API.requisicoes();
        assertThat(feitas)
                .extracting(r -> r.caminho() + "?" + r.consulta().replaceAll("ids=.*", "ids=…"))
                .containsExactly(
                        "/fixtures?league=71&season=2024", "/fixtures?ids=…", "/standings?league=71&season=2024");
        assertThat(feitas).allMatch(r -> ServidorDaApiFootball.CHAVE.equals(r.chave()));
        assertThat(feitas.get(1).consulta().substring(4).split("-")).hasSize(10).isSorted();

        JsonNode pacote = JSON.readTree(bruto.conteudo());
        assertThat(pacote.path("formato").asString()).isEqualTo("api-football/v3");
        assertThat(pacote.path("liga").asInt()).isEqualTo(71);
        assertThat(pacote.path("temporada").asInt()).isEqualTo(2024);
        assertThat(pacote.path("rodada").asString()).isEqualTo("Regular Season - 38");
        assertThat(pacote.path("jogos").path("response").size()).isEqualTo(380);
        assertThat(pacote.path("detalhes").get(0).path("response").size()).isEqualTo(10);
        assertThat(pacote.path("classificacao")
                        .path("response")
                        .get(0)
                        .path("league")
                        .path("standings")
                        .get(0)
                        .size())
                .isEqualTo(20);
        assertThat(bruto.tipoDeConteudo()).isEqualTo("application/json");
        assertThat(bruto.urlDeOrigem())
                .endsWith("/fixtures?league=71&season=2024")
                .doesNotContain("chave");
    }

    @Test
    void semLoteBuscaSoOJogoDoClubeReconhecidoPeloAdversario() {
        conector(false, ServidorDaApiFootball.CHAVE).buscar(contexto(URL_DA_FONTE, rodada38(), "Internacional"));
        // Fortaleza EC x Internacional; os outros 9 jogos começaram no mesmo horário e ficam de fora.
        assertThat(API.requisicoes())
                .extracting(r -> r.caminho() + "?" + r.consulta())
                .containsExactly(
                        "/fixtures?league=71&season=2024", "/fixtures?id=1180732", "/standings?league=71&season=2024");

        API.limpar();
        conector(false, ServidorDaApiFootball.CHAVE).buscar(contexto(URL_DA_FONTE, rodada38(), "Athletico-PR"));
        // Nome do adversário diferente do da API ("Atletico Paranaense"): segue sem cartões, sem palpite.
        assertThat(API.requisicoes()).noneMatch(r -> r.consulta().startsWith("id"));
    }

    @Test
    void jogoDoClubeLongeDaUltimaRodadaUsaARodadaMaisProxima() {
        // Uma semana antes da rodada 38 ficam os jogos da 37.
        Instant semanaAntes =
                Instant.ofEpochSecond(ServidorDaApiFootball.INICIO_DA_RODADA_38).minus(Duration.ofDays(4));
        DadoBruto bruto = conector(true, ServidorDaApiFootball.CHAVE).buscar(contexto(URL_DA_FONTE, semanaAntes));
        assertThat(JSON.readTree(bruto.conteudo()).path("rodada").asString()).isEqualTo("Regular Season - 37");
    }

    @Test
    void semChaveOuSemLigaNaUrlRecusaSemChamarAApi() {
        assertThatThrownBy(() -> conector(true, " ").buscar(contexto(URL_DA_FONTE, rodada38())))
                .isInstanceOf(ColetaRecusadaException.class)
                .hasMessageContaining("API_FOOTBALL_CHAVE");
        assertThatThrownBy(() -> conector(true, ServidorDaApiFootball.CHAVE)
                        .buscar(contexto("https://v3.football.api-sports.io/fixtures?season=2024", rodada38())))
                .isInstanceOf(ColetaRecusadaException.class)
                .hasMessageContaining("league e season");
        assertThat(API.requisicoes()).isEmpty();
    }

    @Test
    void erroDePlanoOuCredencialRecusaELimiteOuFalhaDoServidorDeixaTentarDeNovo() {
        String temporada = "/fixtures?league=71&season=2024";
        API.responder(
                temporada,
                200,
                "{\"errors\":{\"plan\":\"Free plans do not have access to this season\"},\"response\":[]}");
        assertThatThrownBy(() -> buscar())
                .isInstanceOf(ColetaRecusadaException.class)
                .hasMessageContaining("plan: Free plans do not have access to this season")
                .hasMessageNotContaining(ServidorDaApiFootball.CHAVE);

        API.responder(temporada, 200, "{\"errors\":{\"token\":\"Error/Missing application key\"},\"response\":[]}");
        assertThatThrownBy(() -> buscar()).isInstanceOf(ColetaRecusadaException.class);

        API.responder(temporada, 403, "{}");
        assertThatThrownBy(() -> buscar())
                .isInstanceOf(ColetaRecusadaException.class)
                .hasMessageContaining("403");

        API.responder(temporada, 200, "{\"errors\":{\"rateLimit\":\"Too many requests\"},\"response\":[]}");
        assertThatThrownBy(() -> buscar())
                .isInstanceOf(IllegalStateException.class)
                .isNotInstanceOf(ColetaRecusadaException.class)
                .hasMessageContaining("limite");

        API.responder(temporada, 500, "erro");
        assertThatThrownBy(() -> buscar())
                .isInstanceOf(IllegalStateException.class)
                .isNotInstanceOf(ColetaRecusadaException.class);
    }

    private static DadoBruto buscar() {
        return conector(true, ServidorDaApiFootball.CHAVE).buscar(contexto(URL_DA_FONTE, rodada38()));
    }

    private static Instant rodada38() {
        return Instant.ofEpochSecond(ServidorDaApiFootball.INICIO_DA_RODADA_38);
    }

    private static ConectorApiFootball conector(boolean emLote, String chave) {
        PropriedadesDaApiFootball propriedades = new PropriedadesDaApiFootball(
                URI.create(API.url()), chave, emLote, Duration.ofSeconds(5), Duration.ZERO);
        return new ConectorApiFootball(new ClienteApiFootball(propriedades, JSON), propriedades, JSON);
    }

    private static ContextoDeColeta contexto(String url, Instant inicioDoJogo) {
        return contexto(url, inicioDoJogo, "Rival");
    }

    private static ContextoDeColeta contexto(String url, Instant inicioDoJogo, String adversario) {
        UUID clube = UUID.randomUUID();
        FonteDados fonte = new FonteDados(
                UUID.randomUUID(),
                clube,
                "API-Football",
                TipoDeFonte.API_ESPORTIVA,
                url,
                "api-football",
                BigDecimal.ONE,
                ModoDeUso.SO_ALERTAR,
                true,
                List.of(Duration.ofHours(-3)));
        PartidaParaColeta partida = new PartidaParaColeta(
                UUID.randomUUID(), inicioDoJogo, UUID.randomUUID(), adversario, true, false, false);
        return new ContextoDeColeta(clube, fonte, partida, Duration.ofHours(-3));
    }
}
