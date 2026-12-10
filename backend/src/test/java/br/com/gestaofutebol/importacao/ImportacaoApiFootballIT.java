package br.com.gestaofutebol.importacao;

import static br.com.gestaofutebol.suporte.Autenticacao.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.ingestao.aplicacao.ColetaServico;
import br.com.gestaofutebol.ingestao.dominio.ColetaBruta;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.ComApiFootballLocal;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Conector e leitor da API-Football (ADR 0011) de ponta a ponta, com as respostas reais da Série A
 * 2024 servidas por um servidor HTTP local: coleta depois do jogo, pacote gravado na coleta,
 * importação pelo leitor, nomes idênticos ligados sozinhos e o resto na revisão do analista.
 */
@TesteDeIntegracao
class ImportacaoApiFootballIT extends ComApiFootballLocal {

    private static final Duration PRAZO = Duration.ofSeconds(30);

    @Autowired
    MockMvc mvc;

    @Autowired
    Cenario cenario;

    @Autowired
    ColetaServico coletas;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void rodadaRealEntraNoCalendarioDepoisQueOAnalistaLigaACompeticao() throws Exception {
        Clube clube = cenario.novoClube();
        Usuario gestor = cenario.novoUsuario(clube.id(), Perfil.GESTOR);
        Usuario analista = cenario.novoUsuario(clube.id(), Perfil.ANALISTA);
        Time rival = cenario.novoTime();
        UUID competicao = cadastrarCompeticao(gestor);
        // Jogo do clube há 4 h: a coleta de 3 h depois está vencida e a rodada mais próxima nos dados
        // gravados é a 38.
        Instant inicio = Instant.now().minus(Duration.ofHours(4)).truncatedTo(ChronoUnit.MINUTES);
        mvc.perform(post("/api/v1/partidas")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                "{\"competicaoId\":\"%s\",\"rodada\":38,\"dataHora\":\"%s\",\"mandanteId\":\"%s\",\"visitanteId\":\"%s\"}"
                                        .formatted(competicao, inicio, clube.timeId(), rival.id())))
                .andExpect(status().isCreated());
        cadastrarFonte(gestor);

        API.limpar();
        List<ColetaBruta> feitas = coletas.coletarDevidas(clube.id());
        assertThat(feitas).hasSize(1);
        ColetaBruta coleta = feitas.getFirst();
        assertThat(coleta.urlDeOrigem()).endsWith("/fixtures?league=71&season=2024");
        assertThat(API.requisicoes())
                .extracting(r -> r.caminho())
                .containsExactly("/fixtures", "/fixtures", "/standings");

        // A competição da fonte ("Serie A 2024") não tem nome idêntico no clube: nada entra por palpite.
        assertThat(aguardarImportacao(clube.id(), coleta.id())).containsEntry("situacao", "COM_PENDENCIAS");
        assertThat(partidasDaCompeticao(clube.id(), competicao)).isEqualTo(1);
        String fila = mvc.perform(get("/api/v1/importacao/revisao").header("Authorization", bearer(mvc, analista)))
                .andExpect(jsonPath("$.itens[?(@.tipo=='COMPETICAO')].nomeNaFonte", hasItem("Serie A 2024")))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String item = JsonPath.<List<String>>read(fila, "$.itens[?(@.tipo=='COMPETICAO')].id")
                .getFirst();

        mvc.perform(put("/api/v1/importacao/revisao/" + item)
                        .header("Authorization", bearer(mvc, analista))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"entidadeId\":\"" + competicao + "\"}"))
                .andExpect(status().isOk());

        // Reimportada: jogos com os dois nomes idênticos aos do sistema entram; "Grêmio" x "Gremio",
        // "Vasco DA Gama" e "Fortaleza EC" ligam pela normalização.
        UUID gremioCorinthians = partidaImportada(clube.id(), "1180725");
        Map<String, Object> jogo = cenario.noClube(
                clube.id(),
                () -> jdbc.queryForMap(
                        "SELECT situacao, gols_mandante, gols_visitante, resultado_manual FROM partida WHERE id = ?",
                        gremioCorinthians));
        assertThat(jogo)
                .containsEntry("situacao", "ENCERRADA")
                .containsEntry("gols_mandante", 0)
                .containsEntry("gols_visitante", 3)
                .containsEntry("resultado_manual", false);
        assertThat(partidaImportada(clube.id(), "1180732")).isNotNull(); // Fortaleza EC x Internacional
        assertThat(partidaImportada(clube.id(), "1180733")).isNotNull(); // Cuiaba x Vasco DA Gama
        assertThat(partidasDaCompeticao(clube.id(), competicao)).isGreaterThan(100);

        // Os nomes diferentes dos do sistema esperam o analista, com sugestões.
        mvc.perform(get("/api/v1/importacao/revisao")
                        .param("tamanho", "100")
                        .header("Authorization", bearer(mvc, analista)))
                .andExpect(jsonPath(
                        "$.itens[?(@.tipo=='TIME')].nomeNaFonte",
                        hasItems("Atletico Goianiense", "RB Bragantino", "Atletico Paranaense")))
                .andExpect(jsonPath("$.itens[?(@.tipo=='TIME')].nomeNaFonte", not(hasItem("Gremio"))));
    }

    private Map<String, Object> aguardarImportacao(UUID clubeId, UUID coletaId) throws InterruptedException {
        Instant limite = Instant.now().plus(PRAZO);
        while (Instant.now().isBefore(limite)) {
            List<Map<String, Object>> linhas = cenario.noClube(
                    clubeId, () -> jdbc.queryForList("SELECT * FROM importacao_coleta WHERE coleta_id = ?", coletaId));
            if (!linhas.isEmpty()) {
                return linhas.getFirst();
            }
            Thread.sleep(100);
        }
        throw new AssertionError("coleta " + coletaId + " não foi importada");
    }

    private UUID partidaImportada(UUID clubeId, String idNaApi) throws InterruptedException {
        Instant limite = Instant.now().plus(PRAZO);
        while (Instant.now().isBefore(limite)) {
            List<UUID> ids = cenario.noClube(
                    clubeId,
                    () -> jdbc.queryForList(
                            "SELECT entidade_id FROM equivalencia_externa WHERE tipo = 'PARTIDA' AND id_externo = ?",
                            UUID.class,
                            idNaApi));
            if (!ids.isEmpty()) {
                return ids.getFirst();
            }
            Thread.sleep(100);
        }
        throw new AssertionError("jogo " + idNaApi + " da API-Football não foi importado");
    }

    private long partidasDaCompeticao(UUID clubeId, UUID competicao) {
        return cenario.noClube(
                clubeId,
                () -> jdbc.queryForObject(
                        "SELECT count(*) FROM partida WHERE competicao_id = ?", Long.class, competicao));
    }

    private UUID cadastrarCompeticao(Usuario gestor) throws Exception {
        String corpo = mvc.perform(post("/api/v1/competicoes")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Brasileirão Série A\",\"serie\":\"A\",\"temporada\":2024,"
                                + "\"tipo\":\"PONTOS_CORRIDOS\"}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return UUID.fromString(JsonPath.read(corpo, "$.id"));
    }

    private void cadastrarFonte(Usuario gestor) throws Exception {
        mvc.perform(post("/api/v1/fontes")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"API-Football","tipo":"API_ESPORTIVA",\
                                "url":"https://v3.football.api-sports.io/fixtures?league=71&season=2024",\
                                "conector":"api-football","direitoDeColetaConfirmado":true,"pesoDeConfianca":0.9,"modoDeUso":"ALIMENTA_RELATORIO",\
                                "ativa":true,"antecedenciasMin":[-180]}"""))
                .andExpect(status().isCreated());
    }
}
