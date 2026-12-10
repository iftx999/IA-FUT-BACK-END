package br.com.gestaofutebol.importacao.adaptadores.apifootball;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.gestaofutebol.compartilhado.aplicacao.ServicoExternoException;
import br.com.gestaofutebol.importacao.dominio.CatalogoDaFonte.AtletaNaFonte;
import br.com.gestaofutebol.importacao.dominio.CatalogoDaFonte.CampeonatoNaFonte;
import br.com.gestaofutebol.importacao.dominio.CatalogoDaFonte.JogoNaFonte;
import br.com.gestaofutebol.importacao.dominio.CatalogoDaFonte.Nascimentos;
import br.com.gestaofutebol.importacao.dominio.PosicaoGeral;
import br.com.gestaofutebol.ingestao.adaptadores.apifootball.ClienteApiFootball;
import br.com.gestaofutebol.ingestao.adaptadores.apifootball.PropriedadesDaApiFootball;
import br.com.gestaofutebol.ingestao.adaptadores.apifootball.ServidorDaApiFootball;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** Catálogo da API-Football sobre respostas reais gravadas (Fortaleza EC, 2024). */
class CatalogoApiFootballTest {

    private static final ServidorDaApiFootball API = new ServidorDaApiFootball();

    @AfterAll
    static void desligar() {
        API.close();
    }

    @BeforeEach
    void limpar() {
        API.limpar();
    }

    @Test
    void buscaEquipesComPaisEHomonimosESoComTresLetras() {
        var equipes = catalogo(Duration.ZERO).buscarEquipes(" Fortaleza ");
        assertThat(equipes).hasSize(8);
        assertThat(equipes.getFirst().id()).isEqualTo("154");
        assertThat(equipes.getFirst().nome()).isEqualTo("Fortaleza EC");
        assertThat(equipes.getFirst().pais()).isEqualTo("Brazil");
        assertThat(equipes)
                .anyMatch(e -> e.nome().equals("Fortaleza FC") && e.pais().equals("Colombia"));

        assertThat(catalogo(Duration.ZERO).buscarEquipes("Fo")).isEmpty();
        assertThat(API.requisicoes()).hasSize(1);
    }

    @Test
    void soPontosCorridosComRodadasNumeradasEImportavel() {
        List<CampeonatoNaFonte> campeonatos = catalogo(Duration.ZERO).campeonatos("154", 2024);

        assertThat(campeonatos).hasSize(5);
        CampeonatoNaFonte serieA = campeonatos.getFirst();
        assertThat(serieA.id()).isEqualTo("71");
        assertThat(serieA.importavel()).isTrue();
        assertThat(serieA.motivo()).isNull();
        assertThat(serieA.inicio()).isEqualTo(LocalDate.of(2024, 4, 13));
        assertThat(serieA.fim()).isEqualTo(LocalDate.of(2024, 12, 8));
        // Cearense é "League", mas tem semifinal e final.
        assertThat(campeonatos)
                .filteredOn(c -> c.id().equals("609"))
                .singleElement()
                .satisfies(c -> assertThat(c.motivo()).contains("fases"));
        assertThat(campeonatos)
                .filteredOn(c -> List.of("11", "73", "612").contains(c.id()))
                .hasSize(3)
                .allSatisfy(c -> assertThat(c.motivo()).startsWith("Copa"));
    }

    @Test
    void jogosDaEquipeComARodadaComoNumero() {
        List<JogoNaFonte> jogos = catalogo(Duration.ZERO).jogosDaEquipe("71", 2024, "154");
        assertThat(jogos).hasSize(38);
        JogoNaFonte ultimo =
                jogos.stream().filter(j -> j.id().equals("1180732")).findFirst().orElseThrow();
        assertThat(ultimo.rodada()).isEqualTo(38);
        assertThat(ultimo.dataHora()).isEqualTo(Instant.ofEpochSecond(ServidorDaApiFootball.INICIO_DA_RODADA_38));
        assertThat(ultimo.mandante().nome()).isEqualTo("Fortaleza EC");
        assertThat(ultimo.visitante().nome()).isEqualTo("Internacional");
        assertThat(catalogo(Duration.ZERO).urlDaFonte("71", 2024))
                .isEqualTo(API.url() + "/fixtures?league=71&season=2024");
    }

    @Test
    void cacheEvitaRepetirAConsultaEFalhaViraServicoExterno() {
        CatalogoApiFootball comCache = catalogo(Duration.ofHours(1));
        comCache.buscarEquipes("Fortaleza");
        comCache.buscarEquipes("Fortaleza");
        assertThat(API.requisicoes()).hasSize(1);

        API.responder("/teams?search=Fortaleza", 200, "{\"errors\":{\"token\":\"Invalid key\"},\"response\":[]}");
        assertThatThrownBy(() -> catalogo(Duration.ZERO).buscarEquipes("Fortaleza"))
                .isInstanceOf(ServicoExternoException.class)
                .hasMessageContaining("token: Invalid key")
                .hasMessageNotContaining(ServidorDaApiFootball.CHAVE);
        assertThatThrownBy(() -> catalogo(Duration.ZERO).campeonatos("154; drop", 2024))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void elencoAtualComNumeroEPosicaoGeral() {
        List<AtletaNaFonte> elenco = catalogo(Duration.ZERO).elenco("154");

        assertThat(elenco).hasSize(34);
        assertThat(elenco.getFirst()).isEqualTo(new AtletaNaFonte("10186", "João Ricardo", 1, PosicaoGeral.GOLEIRO));
        assertThat(elenco).extracting(AtletaNaFonte::posicao).doesNotContainNull();
        assertThat(elenco)
                .extracting(AtletaNaFonte::posicao)
                .contains(PosicaoGeral.DEFENSOR, PosicaoGeral.MEIO_CAMPISTA, PosicaoGeral.ATACANTE);
        assertThat(API.requisicoes())
                .singleElement()
                .satisfies(r -> assertThat(r.caminho()).isEqualTo("/players/squads"));
    }

    @Test
    void datasDeNascimentoDaTemporadaAteOLimiteDePaginasDoPlano() {
        Nascimentos nascimentos = catalogo(Duration.ZERO).nascimentos("154", 2024);

        // 3 páginas de 20 liberadas; a 4ª, recusada pelo plano grátis, vira aviso.
        assertThat(nascimentos.porAtleta()).hasSize(60);
        assertThat(nascimentos.porAtleta())
                .containsEntry("10413", LocalDate.of(1993, 9, 1))
                .containsEntry("10186", LocalDate.of(1988, 9, 6));
        assertThat(nascimentos.aviso()).contains("só parte").contains("2024");
        assertThat(API.requisicoes()).hasSize(4);
    }

    @Test
    void temporadaForaDoPlanoViraAvisoSemDatasENaoRepeteAConsulta() {
        CatalogoApiFootball comCache = catalogo(Duration.ofHours(1));
        Nascimentos nascimentos = comCache.nascimentos("154", 2026);

        assertThat(nascimentos.porAtleta()).isEmpty();
        assertThat(nascimentos.aviso()).contains("não liberou").contains("2026");
        comCache.nascimentos("154", 2026);
        assertThat(API.requisicoes()).hasSize(1);
    }

    @Test
    void foraDoArNasDatasNaoViraAviso() {
        API.responder("/players?team=154&season=2024", 500, "erro");
        assertThatThrownBy(() -> catalogo(Duration.ZERO).nascimentos("154", 2024))
                .isInstanceOf(ServicoExternoException.class);
    }

    private static CatalogoApiFootball catalogo(Duration cache) {
        PropriedadesDaApiFootball propriedades = new PropriedadesDaApiFootball(
                URI.create(API.url()), ServidorDaApiFootball.CHAVE, true, Duration.ofSeconds(5), cache);
        return new CatalogoApiFootball(cliente(propriedades), propriedades, Clock.systemUTC());
    }

    private static ClienteApiFootball cliente(PropriedadesDaApiFootball propriedades) {
        return new ClienteApiFootball(propriedades, JsonMapper.builder().build());
    }
}
