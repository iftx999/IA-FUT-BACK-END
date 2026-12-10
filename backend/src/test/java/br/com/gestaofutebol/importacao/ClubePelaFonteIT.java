package br.com.gestaofutebol.importacao;

import static br.com.gestaofutebol.suporte.Autenticacao.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.ComApiFootballLocal;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * T035 com as respostas reais gravadas da API-Football: o gestor escolhe o Fortaleza EC (id 154) e a
 * Série A 2024, e a primeira coleta monta o calendário sem passar pela revisão do que ele escolheu.
 */
@TesteDeIntegracao
class ClubePelaFonteIT extends ComApiFootballLocal {

    private static final Duration PRAZO = Duration.ofSeconds(30);
    private static final String SERIE_A =
            "{\"equipeId\":\"154\",\"equipe\":\"Fortaleza EC\",\"temporada\":2024,\"campeonatos\":[\"71\"]}";

    @Autowired
    MockMvc mvc;

    @Autowired
    Cenario cenario;

    @Autowired
    JdbcTemplate jdbc;

    Clube clube;
    Usuario gestor;
    Usuario analista;

    @BeforeEach
    void preparar() {
        clube = cenario.novoClube();
        gestor = cenario.novoUsuario(clube.id(), Perfil.GESTOR);
        analista = cenario.novoUsuario(clube.id(), Perfil.ANALISTA);
    }

    @Test
    void escolheAEquipeEOsCampeonatosComOQueDaParaImportar() throws Exception {
        mvc.perform(get("/api/v1/clube-pela-fonte/equipes")
                        .param("nome", "Fortaleza")
                        .header("Authorization", bearer(mvc, analista)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("154"))
                .andExpect(jsonPath("$[0].nome").value("Fortaleza EC"))
                .andExpect(jsonPath("$[0].pais").value("Brazil"))
                .andExpect(jsonPath("$[?(@.id=='1147')].pais", hasItem("Colombia")));

        mvc.perform(get("/api/v1/clube-pela-fonte/campeonatos")
                        .param("equipeId", "154")
                        .param("temporada", "2024")
                        .header("Authorization", bearer(mvc, gestor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nome").value("Serie A"))
                .andExpect(jsonPath("$[0].importavel").value(true))
                .andExpect(jsonPath("$[0].inicio").value("2024-04-13"))
                .andExpect(jsonPath("$[?(@.nome=='Cearense - 1')].importavel", hasItem(false)))
                .andExpect(jsonPath(
                        "$[?(@.nome=='Cearense - 1')].motivo", hasItem(org.hamcrest.Matchers.containsString("fases"))))
                .andExpect(jsonPath(
                        "$[?(@.nome=='Copa Do Brasil')].motivo",
                        hasItem(org.hamcrest.Matchers.containsString("Copa"))));
    }

    @Test
    void vincularMontaOCalendarioSemRevisaoDoQueOGestorEscolheuERepetirNaoDuplica() throws Exception {
        String corpo = mvc.perform(post("/api/v1/clube-pela-fonte")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(SERIE_A))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nome").value("Serie A"))
                .andExpect(jsonPath("$[0].novo").value(true))
                .andExpect(jsonPath("$[0].aviso").doesNotExist())
                .andReturn()
                .getResponse()
                .getContentAsString();
        UUID competicao = UUID.fromString(JsonPath.read(corpo, "$[0].competicaoId"));
        UUID inicial = UUID.fromString(JsonPath.read(corpo, "$[0].partidaInicialId"));
        UUID coleta = UUID.fromString(JsonPath.read(corpo, "$[0].coletaId"));

        // O jogo mais próximo de hoje é o último da temporada: Fortaleza EC 3 x 0 Internacional.
        aguardarImportacao(coleta);
        Map<String, Object> jogo = noClube(
                "SELECT p.situacao, p.gols_mandante, p.gols_visitante, p.mandante_id,"
                        + " r.numero FROM partida p JOIN rodada r ON r.id = p.rodada_id WHERE p.id = ?",
                inicial);
        assertThat(jogo)
                .containsEntry("situacao", "ENCERRADA")
                .containsEntry("gols_mandante", 3)
                .containsEntry("gols_visitante", 0)
                .containsEntry("mandante_id", clube.timeId())
                .containsEntry("numero", 38);
        assertThat(partidaDaFonte("1180732")).isEqualTo(inicial);
        assertThat(contar("SELECT count(*) FROM partida WHERE competicao_id = ?", competicao))
                .isGreaterThan(100);
        assertThat(contar(
                        "SELECT count(*) FROM partida WHERE competicao_id = ? AND ? IN (mandante_id, visitante_id)",
                        competicao,
                        clube.timeId()))
                .isGreaterThan(20);
        mvc.perform(get("/api/v1/importacao/revisao")
                        .param("tamanho", "100")
                        .header("Authorization", bearer(mvc, analista)))
                .andExpect(jsonPath("$.itens[?(@.tipo=='COMPETICAO')]").isEmpty())
                .andExpect(jsonPath("$.itens[*].nomeNaFonte", not(hasItem("Fortaleza EC"))))
                .andExpect(jsonPath("$.itens[*].nomeNaFonte", hasItem("RB Bragantino")));

        mvc.perform(get("/api/v1/clube-pela-fonte").header("Authorization", bearer(mvc, analista)))
                .andExpect(jsonPath("$.equipeId").value("154"))
                .andExpect(jsonPath("$.equipe").value("Fortaleza EC"))
                .andExpect(jsonPath("$.competicoes[0].competicaoId").value(competicao.toString()))
                .andExpect(jsonPath("$.competicoes[0].temporada").value(2024));

        // De novo: nada duplicado, sem nova coleta.
        mvc.perform(post("/api/v1/clube-pela-fonte")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(SERIE_A))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].novo").value(false))
                .andExpect(jsonPath("$[0].competicaoId").value(competicao.toString()))
                .andExpect(jsonPath("$[0].coletaId").doesNotExist());
        assertThat(contar("SELECT count(*) FROM fonte_dados")).isEqualTo(1);
        assertThat(contar("SELECT count(*) FROM competicao")).isEqualTo(1);
        assertThat(contar("SELECT count(*) FROM coleta_bruta")).isEqualTo(1);
    }

    @Test
    void campeonatoComFasesNaoEVinculadoEOAnalistaNaoVincula() throws Exception {
        mvc.perform(post("/api/v1/clube-pela-fonte")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(SERIE_A.replace("\"71\"", "\"609\"")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", org.hamcrest.Matchers.startsWith("Cearense - 1:")));
        mvc.perform(post("/api/v1/clube-pela-fonte")
                        .header("Authorization", bearer(mvc, analista))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(SERIE_A))
                .andExpect(status().isForbidden());
        assertThat(contar("SELECT count(*) FROM fonte_dados")).isZero();
    }

    @Test
    void fonteForaDoArViraErroDeServicoExterno() throws Exception {
        API.responder("/teams?search=Fortaleza", 500, "erro");
        try {
            mvc.perform(get("/api/v1/clube-pela-fonte/equipes")
                            .param("nome", "Fortaleza")
                            .header("Authorization", bearer(mvc, gestor)))
                    .andExpect(status().isBadGateway())
                    .andExpect(jsonPath("$.title").value("Fonte externa indisponível"));
        } finally {
            API.limpar();
        }
    }

    private void aguardarImportacao(UUID coletaId) throws InterruptedException {
        Instant limite = Instant.now().plus(PRAZO);
        while (Instant.now().isBefore(limite)) {
            if (contar("SELECT count(*) FROM importacao_coleta WHERE coleta_id = ?", coletaId) > 0) {
                return;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("coleta " + coletaId + " não foi importada");
    }

    private UUID partidaDaFonte(String id) {
        return cenario.noClube(
                clube.id(),
                () -> jdbc.queryForObject(
                        "SELECT entidade_id FROM equivalencia_externa WHERE tipo = 'PARTIDA' AND id_externo = ?",
                        UUID.class,
                        id));
    }

    private Map<String, Object> noClube(String sql, Object... parametros) {
        return cenario.noClube(clube.id(), () -> jdbc.queryForMap(sql, parametros));
    }

    private long contar(String sql, Object... parametros) {
        return cenario.noClube(clube.id(), () -> jdbc.queryForObject(sql, Long.class, parametros));
    }
}
