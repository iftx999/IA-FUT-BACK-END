package br.com.gestaofutebol.importacao;

import static br.com.gestaofutebol.suporte.Autenticacao.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Posicao;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.ingestao.adaptadores.apifootball.ServidorDaApiFootball;
import br.com.gestaofutebol.ingestao.aplicacao.ColetaServico;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.ComApiFootballLocal;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * T036 com as respostas reais gravadas da API-Football. O elenco gravado é o atual (dez/2026) e o cartão
 * gravado é do Tinga, na rodada 38 de 2024, quando ele jogava no Fortaleza: o teste serve o elenco com
 * ele de volta, como estava naquela temporada.
 */
@TesteDeIntegracao
class ElencoPelaFonteIT extends ComApiFootballLocal {

    private static final Duration PRAZO = Duration.ofSeconds(30);
    private static final String SERIE_A =
            "{\"equipeId\":\"154\",\"equipe\":\"Fortaleza EC\",\"temporada\":2024,\"campeonatos\":[\"71\"]}";
    private static final String TINGA = "10413";

    @Autowired
    MockMvc mvc;

    @Autowired
    Cenario cenario;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ColetaServico coletas;

    Clube clube;
    Usuario gestor;
    Usuario analista;

    @BeforeEach
    void preparar() {
        clube = cenario.novoClube();
        gestor = cenario.novoUsuario(clube.id(), Perfil.GESTOR);
        analista = cenario.novoUsuario(clube.id(), Perfil.ANALISTA);
        API.limpar();
        API.responder("/players/squads?team=154", 200, elencoComOTinga());
    }

    @AfterEach
    void limpar() {
        API.limpar();
    }

    @Test
    void cartaoDoAtletaAdicionadoPelaFonteEntraSemRevisaoDeNome() throws Exception {
        String vinculo = vincular();
        UUID partida = UUID.fromString(JsonPath.read(vinculo, "$[0].partidaInicialId"));
        UUID primeira = UUID.fromString(JsonPath.read(vinculo, "$[0].coletaId"));
        aguardarImportacao(primeira);
        // Antes: o Tinga não está no elenco, e o cartão dele espera a revisão.
        assertThat(cartoesDoClube()).isZero();
        revisao().andExpect(jsonPath("$.itens[*].nomeNaFonte", hasItem("Tinga")));

        elenco(analista)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.equipe").value("Fortaleza EC"))
                .andExpect(jsonPath("$.temporada").value(2024))
                .andExpect(jsonPath("$.aviso", containsString("só parte")))
                .andExpect(jsonPath("$.atletas.length()").value(35))
                .andExpect(jsonPath("$.atletas[0].nome").value("João Ricardo"))
                .andExpect(jsonPath("$.atletas[0].numero").value(1))
                .andExpect(jsonPath("$.atletas[0].posicaoGeral").value("GOLEIRO"))
                .andExpect(jsonPath("$.atletas[0].posicaoSugerida").value("GOLEIRO"))
                .andExpect(jsonPath("$.atletas[0].dataNascimento").value("1988-09-06"))
                .andExpect(jsonPath("$.atletas[?(@.id=='10413')].posicaoGeral", hasItem("DEFENSOR")))
                .andExpect(jsonPath("$.atletas[?(@.id=='10413')].posicaoSugerida", hasItem((Object) null)))
                .andExpect(jsonPath("$.atletas[?(@.id=='10413')].dataNascimento", hasItem("1993-09-01")))
                .andExpect(jsonPath("$.atletas[?(@.id=='10413')].noElenco", hasItem((Object) null)));

        adicionar(analista, TINGA, "ZAGUEIRO", "1993-09-01").andExpect(status().isForbidden());
        String linha = adicionar(gestor, TINGA, "ZAGUEIRO", "1993-09-01")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.noElenco.nome").value("Tinga"))
                .andExpect(jsonPath("$.noElenco.posicao").value("ZAGUEIRO"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        UUID tinga = UUID.fromString(JsonPath.read(linha, "$.noElenco.id"));
        assertThat(cenario.noClube(
                        clube.id(),
                        () -> jdbc.queryForObject(
                                "SELECT data_nascimento::text FROM atleta WHERE id = ?", String.class, tinga)))
                .isEqualTo("1993-09-01");
        adicionar(gestor, TINGA, "ZAGUEIRO", "1993-09-01").andExpect(status().isConflict());
        revisao().andExpect(jsonPath("$.itens[*].nomeNaFonte", not(hasItem("Tinga"))));

        // Coleta depois da ligação: o cartão entra direto para o atleta.
        UUID segunda = cenario.noClube(
                clube.id(), () -> coletas.reexecutar(clube.id(), primeira).id());
        aguardarImportacao(segunda);
        assertThat(cenario.noClube(
                        clube.id(),
                        () -> jdbc.queryForObject(
                                "SELECT count(*) FROM cartao WHERE atleta_id = ? AND partida_id = ? AND tipo = 'AMARELO'",
                                Long.class,
                                tinga,
                                partida)))
                .isEqualTo(1);
        elenco(gestor).andExpect(jsonPath("$.atletas[?(@.id=='10413')].noElenco.id", hasItem(tinga.toString())));
    }

    @Test
    void atletaQueJaEstavaNoElencoELigadoSemDuplicar() throws Exception {
        aguardarImportacao(UUID.fromString(JsonPath.read(vincular(), "$[0].coletaId")));
        Atleta joao = cenario.novoAtleta(clube.id(), "Joao Ricardo", Posicao.GOLEIRO);

        elenco(gestor)
                .andExpect(jsonPath("$.atletas[0].homonimo.id").value(joao.id().toString()))
                .andExpect(jsonPath("$.atletas[0].noElenco").doesNotExist());
        ligar(analista, "10186", joao.id()).andExpect(status().isForbidden());
        ligar(gestor, "10186", joao.id())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.noElenco.id").value(joao.id().toString()))
                .andExpect(jsonPath("$.homonimo").doesNotExist());
        // O mesmo atleta do clube não liga a outro da fonte.
        ligar(gestor, "286927", joao.id()).andExpect(status().isConflict());
        assertThat(cenario.noClube(clube.id(), () -> jdbc.queryForObject("SELECT count(*) FROM atleta", Long.class)))
                .isEqualTo(1);
    }

    @Test
    void semVinculoComAFonteNaoHaElencoEAtletaForaDoElencoDaFonteNaoEntra() throws Exception {
        elenco(gestor)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("Montar pela fonte")));
        vincular();
        adicionar(gestor, "999999", "ZAGUEIRO", "1993-09-01").andExpect(status().isNotFound());
        adicionar(gestor, TINGA, "ZAGUEIRO", "2999-01-01").andExpect(status().isBadRequest());
    }

    @Test
    void temporadaForaDoPlanoListaSemDatasComAviso() throws Exception {
        vincular();
        mvc.perform(get("/api/v1/clube-pela-fonte/elenco")
                        .param("temporada", "2026")
                        .header("Authorization", bearer(mvc, gestor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aviso", containsString("não liberou")))
                .andExpect(jsonPath("$.atletas[0].dataNascimento").doesNotExist());
    }

    private String vincular() throws Exception {
        return mvc.perform(post("/api/v1/clube-pela-fonte")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(SERIE_A))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    private ResultActions elenco(Usuario quem) throws Exception {
        return mvc.perform(get("/api/v1/clube-pela-fonte/elenco")
                .param("temporada", "2024")
                .header("Authorization", bearer(mvc, quem)));
    }

    private ResultActions adicionar(Usuario quem, String id, String posicao, String nascimento) throws Exception {
        return mvc.perform(post("/api/v1/clube-pela-fonte/elenco/" + id + "/adicionar")
                .header("Authorization", bearer(mvc, quem))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"temporada\":2024,\"posicao\":\"%s\",\"dataNascimento\":\"%s\"}"
                        .formatted(posicao, nascimento)));
    }

    private ResultActions ligar(Usuario quem, String id, UUID atleta) throws Exception {
        return mvc.perform(post("/api/v1/clube-pela-fonte/elenco/" + id + "/ligar")
                .header("Authorization", bearer(mvc, quem))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"temporada\":2024,\"atletaId\":\"%s\"}".formatted(atleta)));
    }

    private ResultActions revisao() throws Exception {
        return mvc.perform(get("/api/v1/importacao/revisao")
                .param("tamanho", "100")
                .header("Authorization", bearer(mvc, analista)));
    }

    private long cartoesDoClube() {
        return cenario.noClube(clube.id(), () -> jdbc.queryForObject("SELECT count(*) FROM cartao", Long.class));
    }

    private void aguardarImportacao(UUID coletaId) throws InterruptedException {
        Instant limite = Instant.now().plus(PRAZO);
        while (Instant.now().isBefore(limite)) {
            Long feitas = cenario.noClube(
                    clube.id(),
                    () -> jdbc.queryForObject(
                            "SELECT count(*) FROM importacao_coleta WHERE coleta_id = ?", Long.class, coletaId));
            if (feitas > 0) {
                return;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("coleta " + coletaId + " não foi importada");
    }

    /** O elenco gravado com o Tinga (lateral do Fortaleza em 2024) de volta. */
    private static String elencoComOTinga() {
        JsonMapper json = JsonMapper.builder().build();
        ObjectNode corpo = (ObjectNode) json.readTree(ServidorDaApiFootball.recurso("elenco/elenco-fortaleza.json"));
        ArrayNode atletas = (ArrayNode) corpo.path("response").get(0).path("players");
        atletas.addObject()
                .put("id", 10413)
                .put("name", "Tinga")
                .put("age", 33)
                .put("number", 2)
                .put("position", "Defender");
        return json.writeValueAsString(corpo);
    }
}
