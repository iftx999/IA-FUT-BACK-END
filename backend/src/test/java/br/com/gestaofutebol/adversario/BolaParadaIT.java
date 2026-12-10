package br.com.gestaofutebol.adversario;

import static br.com.gestaofutebol.suporte.Autenticacao.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.adversario.dominio.BolaParada;
import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.ingestao.aplicacao.ColetaServico;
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
 * Bola parada (T027) de ponta a ponta com as respostas reais da Série A 2024: a rodada 38 importada
 * pela API-Football traz o gol de pênalti de Yuri Alberto (Grêmio 0 x 3 Corinthians, 45+1'). O pênalti
 * vira fato verificado, o dossiê do jogo contra o Corinthians mostra o cobrador com a origem, e o
 * relatório leva a seção de bola parada. Contra um time sem cobrança, cada item é "sem dado".
 */
@TesteDeIntegracao
class BolaParadaIT extends ComApiFootballLocal {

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
    void penaltis_da_fonte_chegam_ao_dossie_e_ao_relatorio_e_sem_dado_por_item_quando_faltam() throws Exception {
        Clube clube = cenario.novoClube();
        Usuario gestor = cenario.novoUsuario(clube.id(), Perfil.GESTOR);
        Usuario analista = cenario.novoUsuario(clube.id(), Perfil.ANALISTA);
        Time rival = cenario.novoTime();
        UUID competicao = cadastrarCompeticao(gestor);
        Instant inicio = Instant.now().minus(Duration.ofHours(4)).truncatedTo(ChronoUnit.MINUTES);
        UUID contraORival = lancarPartida(gestor, competicao, inicio, clube.timeId(), rival.id());
        cadastrarFonte(gestor);

        API.limpar();
        UUID coleta = coletas.coletarDevidas(clube.id()).getFirst().id();
        aguardarImportacao(clube.id(), coleta);
        ligarCompeticao(analista, competicao);
        UUID gremioCorinthians = partidaImportada(clube.id(), "1180725");

        // O outro pênalti da rodada (Bahia x Atletico Goianiense) espera o analista ligar o nome do time:
        // jogo que não entrou no calendário não vira fato.
        List<Map<String, Object>> penaltis = aguardarPenaltis(clube.id(), 1);
        assertThat(penaltis).hasSize(1);
        Map<String, Object> yuri = penaltis.stream()
                .filter(p -> gremioCorinthians.equals(p.get("partida_id")))
                .findFirst()
                .orElseThrow();
        assertThat((String) yuri.get("valor"))
                .contains("\"atleta\": \"Yuri Alberto\"")
                .contains("\"resultado\": \"CONVERTIDO\"")
                .contains("\"minuto\": \"46\"");
        assertThat(yuri.get("confianca")).isEqualTo("RUMOR");

        UUID corinthians = jdbc.queryForObject("SELECT id FROM time_futebol WHERE nome = 'Corinthians'", UUID.class);
        UUID contraOCorinthians = lancarPartida(
                gestor,
                competicao,
                Instant.now().plus(Duration.ofDays(3)).truncatedTo(ChronoUnit.MINUTES),
                clube.timeId(),
                corinthians);

        mvc.perform(post("/api/v1/partidas/" + contraOCorinthians + "/dossies")
                        .header("Authorization", bearer(mvc, analista)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bolaParada.penaltis.valor.cobrancas").value(1))
                .andExpect(jsonPath("$.bolaParada.penaltis.valor.convertidas").value(1))
                .andExpect(jsonPath("$.bolaParada.penaltis.valor.cobradores[*].nome", contains("Yuri Alberto")))
                .andExpect(jsonPath("$.bolaParada.penaltis.semDado").value(nullValue()))
                .andExpect(jsonPath(
                        "$.bolaParada.penaltis.origens[?(@.tipo=='PARTIDA')].id",
                        contains(gremioCorinthians.toString())))
                .andExpect(jsonPath(
                        "$.bolaParada.penaltis.origens[?(@.tipo=='FATO')].id",
                        hasItem(yuri.get("id").toString())))
                .andExpect(jsonPath("$.bolaParada.faltas.valor").value(nullValue()))
                .andExpect(jsonPath("$.bolaParada.faltas.semDado").value(BolaParada.SEM_FALTAS))
                .andExpect(jsonPath("$.bolaParada.escanteios.semDado").value(BolaParada.SEM_ESCANTEIOS));

        String relatorio = mvc.perform(post("/api/v1/partidas/" + contraOCorinthians + "/relatorios")
                        .header("Authorization", bearer(mvc, analista)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(JsonPath.<List<String>>read(relatorio, "$.secoes[?(@.codigo=='BOLA_PARADA')].afirmacoes[*].texto"))
                .anySatisfy(t -> assertThat(t).contains("Yuri Alberto"));
        assertThat(JsonPath.<List<String>>read(relatorio, "$.secoes[?(@.codigo=='BOLA_PARADA')].semDado[*]"))
                .containsExactly(
                        "Cobranças de falta: sem dado. " + BolaParada.SEM_FALTAS + ".",
                        "Escanteios: sem dado. " + BolaParada.SEM_ESCANTEIOS + ".");

        // O rival não tem cobrança registrada: "sem dado", nunca zero.
        mvc.perform(post("/api/v1/partidas/" + contraORival + "/dossies")
                        .header("Authorization", bearer(mvc, analista)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bolaParada.penaltis.valor").value(nullValue()))
                .andExpect(jsonPath("$.bolaParada.penaltis.semDado").value(BolaParada.SEM_PENALTIS));
        String semBola = mvc.perform(post("/api/v1/partidas/" + contraORival + "/relatorios")
                        .header("Authorization", bearer(mvc, analista)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(JsonPath.<List<Object>>read(semBola, "$.secoes[?(@.codigo=='BOLA_PARADA')].afirmacoes[*]"))
                .isEmpty();
        assertThat(JsonPath.<List<String>>read(semBola, "$.secoes[?(@.codigo=='BOLA_PARADA')].semDado[*]"))
                .hasSize(3)
                .first()
                .isEqualTo("Pênaltis: sem dado. " + BolaParada.SEM_PENALTIS + ".");
    }

    private void ligarCompeticao(Usuario analista, UUID competicao) throws Exception {
        String fila = mvc.perform(get("/api/v1/importacao/revisao").header("Authorization", bearer(mvc, analista)))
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
    }

    private List<Map<String, Object>> aguardarPenaltis(UUID clubeId, int quantos) throws InterruptedException {
        Instant limite = Instant.now().plus(PRAZO);
        List<Map<String, Object>> linhas = List.of();
        while (Instant.now().isBefore(limite)) {
            linhas = cenario.noClube(
                    clubeId,
                    () -> jdbc.queryForList(
                            "SELECT id, partida_id, valor::text AS valor, confianca FROM fato_verificado"
                                    + " WHERE tipo = 'PENALTI'"));
            if (linhas.size() >= quantos) {
                return linhas;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("esperava " + quantos + " pênaltis, vieram " + linhas.size());
    }

    private void aguardarImportacao(UUID clubeId, UUID coletaId) throws InterruptedException {
        Instant limite = Instant.now().plus(PRAZO);
        while (Instant.now().isBefore(limite)) {
            Long n = cenario.noClube(
                    clubeId,
                    () -> jdbc.queryForObject(
                            "SELECT count(*) FROM importacao_coleta WHERE coleta_id = ?", Long.class, coletaId));
            if (n > 0) {
                return;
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

    private UUID lancarPartida(Usuario gestor, UUID competicao, Instant quando, UUID mandante, UUID visitante)
            throws Exception {
        String corpo = mvc.perform(post("/api/v1/partidas")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                "{\"competicaoId\":\"%s\",\"rodada\":38,\"dataHora\":\"%s\",\"mandanteId\":\"%s\",\"visitanteId\":\"%s\"}"
                                        .formatted(competicao, quando, mandante, visitante)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return UUID.fromString(JsonPath.read(corpo, "$.id"));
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
