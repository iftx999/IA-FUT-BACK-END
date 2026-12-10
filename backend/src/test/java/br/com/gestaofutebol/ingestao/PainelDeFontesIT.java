package br.com.gestaofutebol.ingestao;

import static br.com.gestaofutebol.suporte.Autenticacao.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.ingestao.aplicacao.ColetaServico;
import br.com.gestaofutebol.ingestao.dominio.ColetaBruta;
import br.com.gestaofutebol.ingestao.dominio.ColetasBrutas;
import br.com.gestaofutebol.ingestao.dominio.ConflitoDeFontes;
import br.com.gestaofutebol.ingestao.dominio.StatusDaColeta;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.ConectorProgramavel;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** T019: painel de saúde das fontes, ações do analista e histórico. */
@TesteDeIntegracao
class PainelDeFontesIT {

    private static final Duration PRAZO = Duration.ofSeconds(20);

    @Autowired
    MockMvc mvc;

    @Autowired
    Cenario cenario;

    @Autowired
    ColetaServico coletas;

    @Autowired
    ColetasBrutas coletasBrutas;

    @Autowired
    ConectorProgramavel conector;

    @Autowired
    RabbitTemplate rabbit;

    @Autowired
    JdbcTemplate jdbc;

    Clube clube;
    Usuario gestor;
    Usuario analista;
    Usuario comissao;
    Competicao competicao;

    @BeforeEach
    void preparar() {
        clube = cenario.novoClube();
        gestor = cenario.novoUsuario(clube.id(), Perfil.GESTOR);
        analista = cenario.novoUsuario(clube.id(), Perfil.ANALISTA);
        comissao = cenario.novoUsuario(clube.id(), Perfil.COMISSAO_TECNICA);
        competicao = cenario.novaCompeticao(clube.id());
    }

    @Test
    void estadoDeCadaFonteDepoisDeSucessoEFalhaEReexecucaoNoHistorico() throws Exception {
        jogoDaqui(Duration.ofMinutes(90));
        jogoDaqui(Duration.ofDays(3));
        UUID boa = cadastrarFonte("Fonte boa", "[120, 30]", true);
        UUID quebrada = cadastrarFonte("Fonte quebrada", "[120]", true);
        UUID pausada = cadastrarFonte("Fonte pausada", "[120]", false);
        conector.sempreFalha(quebrada);
        assertThat(coletas.coletarDevidas(clube.id())).hasSize(2);

        // Com falha primeiro; a ativa mostra a próxima janela (30 min antes do jogo de daqui a 90 min).
        mvc.perform(get("/api/v1/painel-de-fontes").header("Authorization", bearer(mvc, analista)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].nome").value("Fonte quebrada"))
                .andExpect(jsonPath("$[0].status").value("COM_FALHA"))
                .andExpect(jsonPath("$[0].ultimaComSucesso").value(nullValue()))
                .andExpect(jsonPath("$[0].ultimoErro", containsString("fonte fora do ar")))
                .andExpect(jsonPath("$[0].taxaDeFalha").value(1.0))
                .andExpect(jsonPath("$[1].nome").value("Fonte boa"))
                .andExpect(jsonPath("$[1].status").value("ATIVA"))
                .andExpect(jsonPath("$[1].ultimaComSucesso").isNotEmpty())
                .andExpect(jsonPath("$[1].taxaDeFalha").value(0.0))
                .andExpect(jsonPath("$[1].coletasRecentes").value(1))
                .andExpect(jsonPath("$[1].bytesRecentes").isNumber())
                .andExpect(jsonPath("$[1].proximaColeta").isNotEmpty())
                .andExpect(jsonPath("$[2].nome").value("Fonte pausada"))
                .andExpect(jsonPath("$[2].status").value("DESATIVADA"))
                .andExpect(jsonPath("$[2].proximaColeta").value(nullValue()));

        // Reexecutar a coleta que falhou, agora com a fonte de volta: nova coleta ligada à original.
        ColetaBruta falha = unicaColeta(quebrada);
        conector.normal(quebrada);
        String resposta = mvc.perform(post("/api/v1/coletas/" + falha.id() + "/reexecutar")
                        .header("Authorization", bearer(mvc, analista)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.reexecucaoDe").value(falha.id().toString()))
                .andExpect(jsonPath("$.antecedenciaMin").value(120))
                .andReturn()
                .getResponse()
                .getContentAsString();
        UUID nova = UUID.fromString(JsonPath.read(resposta, "$.id"));
        aguardar(() -> statusDa(nova) == StatusDaColeta.CONCLUIDA, "a reexecução terminou");
        mvc.perform(get("/api/v1/painel-de-fontes").header("Authorization", bearer(mvc, analista)))
                .andExpect(jsonPath("$[?(@.nome=='Fonte quebrada')].status").value("ATIVA"))
                .andExpect(
                        jsonPath("$[?(@.nome=='Fonte quebrada')].taxaDeFalha").value(0.5));
        // A original continua lá, como falhou.
        assertThat(statusDa(falha.id())).isEqualTo(StatusDaColeta.FALHOU);

        mvc.perform(get("/api/v1/painel-de-fontes/historico").header("Authorization", bearer(mvc, gestor)))
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].tipo").value("REEXECUTAR_COLETA"))
                .andExpect(jsonPath("$.itens[0].usuario").value(analista.nome()))
                .andExpect(jsonPath("$.itens[0].alvoId").value(nova.toString()))
                .andExpect(jsonPath("$.itens[0].descricao")
                        .value("Reexecutou a coleta de Fonte quebrada (2 h antes do jogo)"));

        // Fonte pausada não coleta, nem à mão.
        mvc.perform(put("/api/v1/fontes/" + quebrada + "/situacao")
                        .header("Authorization", bearer(mvc, analista))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ativa\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativa").value(false));
        mvc.perform(post("/api/v1/coletas/" + falha.id() + "/reexecutar")
                        .header("Authorization", bearer(mvc, analista)))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/v1/fontes/" + pausada + "/situacao")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ativa\":true}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/painel-de-fontes").header("Authorization", bearer(mvc, analista)))
                .andExpect(jsonPath("$[?(@.nome=='Fonte quebrada')].status").value("DESATIVADA"))
                .andExpect(jsonPath("$[?(@.nome=='Fonte pausada')].status").value("ATIVA"));
        mvc.perform(get("/api/v1/painel-de-fontes/historico").header("Authorization", bearer(mvc, analista)))
                .andExpect(jsonPath("$.itens", hasSize(3)))
                .andExpect(jsonPath("$.itens[0].tipo").value("ATIVAR_FONTE"))
                .andExpect(jsonPath("$.itens[0].usuario").value(gestor.nome()))
                .andExpect(jsonPath("$.itens[1].tipo").value("PAUSAR_FONTE"))
                .andExpect(jsonPath("$.itens[1].descricao").value("Pausou a fonte Fonte quebrada"));
    }

    @Test
    void conflitoDeFontesEntraNaRevisaoUmaVezEOAnalistaEscolheOValorCerto() throws Exception {
        UUID partida = jogoDaqui(Duration.ofDays(2)).id();
        var valores = List.of(
                new ConflitoDeFontes.Valor("API esportiva", "2 x 1"),
                new ConflitoDeFontes.Valor("Tabela oficial", "2 x 2"));
        var primeiro = new ConflitoDeFontes(
                UUID.randomUUID(), clube.id(), partida, "Clube x Rival, 06/12", "placar", valores, Instant.now());
        var repetido = new ConflitoDeFontes(
                UUID.randomUUID(), clube.id(), partida, "Clube x Rival, 06/12", "placar", valores, Instant.now());
        rabbit.convertAndSend("gf.ingestao", "coleta.conflito", primeiro);
        rabbit.convertAndSend("gf.ingestao", "coleta.conflito", primeiro);
        rabbit.convertAndSend("gf.ingestao", "coleta.conflito", repetido);
        aguardar(() -> conflitosGravados() >= 1, "o conflito chegou ao painel");
        Thread.sleep(500);
        assertThat(conflitosGravados()).isEqualTo(1);

        String lista = mvc.perform(get("/api/v1/conflitos").header("Authorization", bearer(mvc, analista)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].dado").value("placar"))
                .andExpect(jsonPath("$.itens[0].valores[1].fonte").value("Tabela oficial"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String id = JsonPath.read(lista, "$.itens[0].id");

        mvc.perform(post("/api/v1/conflitos/" + id + "/resolver")
                        .header("Authorization", bearer(mvc, comissao))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fonte\":\"Tabela oficial\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/conflitos/" + id + "/resolver")
                        .header("Authorization", bearer(mvc, analista))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fonte\":\"Fonte inventada\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/conflitos/" + id + "/resolver")
                        .header("Authorization", bearer(mvc, analista))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fonte\":\"Tabela oficial\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("RESOLVIDO"))
                .andExpect(jsonPath("$.valorEscolhido").value("Tabela oficial: 2 x 2"));
        mvc.perform(post("/api/v1/conflitos/" + id + "/resolver")
                        .header("Authorization", bearer(mvc, analista))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fonte\":\"Tabela oficial\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/conflitos").header("Authorization", bearer(mvc, analista)))
                .andExpect(jsonPath("$.itens", hasSize(0)));
        mvc.perform(get("/api/v1/painel-de-fontes/historico").header("Authorization", bearer(mvc, analista)))
                .andExpect(jsonPath("$.itens[0].tipo").value("RESOLVER_CONFLITO"))
                .andExpect(jsonPath("$.itens[0].descricao")
                        .value("Resolveu o conflito de placar em Clube x Rival, 06/12: vale Tabela oficial: 2 x 2"));
    }

    @Test
    void soAnalistaEGestorEOutroClubeNaoVeNada() throws Exception {
        UUID fonte = cadastrarFonte("Fonte boa", "[120]", true);
        mvc.perform(get("/api/v1/painel-de-fontes").header("Authorization", bearer(mvc, comissao)))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/fontes/" + fonte + "/situacao")
                        .header("Authorization", bearer(mvc, comissao))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ativa\":false}"))
                .andExpect(status().isForbidden());
        Clube outro = cenario.novoClube();
        Usuario analistaDoOutro = cenario.novoUsuario(outro.id(), Perfil.ANALISTA);
        mvc.perform(get("/api/v1/painel-de-fontes").header("Authorization", bearer(mvc, analistaDoOutro)))
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(put("/api/v1/fontes/" + fonte + "/situacao")
                        .header("Authorization", bearer(mvc, analistaDoOutro))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ativa\":false}"))
                .andExpect(status().isNotFound());
        // Métricas da coleta: monitoramento do gestor, não do analista.
        jogoDaqui(Duration.ofMinutes(90));
        coletas.coletarDevidas(clube.id());
        mvc.perform(get("/actuator/metrics/gf.ingestao.coleta").header("Authorization", bearer(mvc, gestor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableTags[?(@.tag=='conector')].values[0]")
                        .value("teste"));
        mvc.perform(get("/actuator/metrics/gf.ingestao.coleta").header("Authorization", bearer(mvc, analista)))
                .andExpect(status().isForbidden());
    }

    private Partida jogoDaqui(Duration daqui) {
        Instant quando = Instant.now().plus(daqui).truncatedTo(ChronoUnit.MINUTES);
        return cenario.novaPartida(
                competicao, 1, quando, clube.timeId(), cenario.novoTime().id());
    }

    private UUID cadastrarFonte(String nome, String antecedencias, boolean ativa) throws Exception {
        String resposta = mvc.perform(post("/api/v1/fontes")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"%s","tipo":"API_ESPORTIVA","url":"https://fonte.teste","conector":"teste","direitoDeColetaConfirmado":true,\
                                "pesoDeConfianca":0.9,"modoDeUso":"ALIMENTA_RELATORIO","ativa":%s,\
                                "antecedenciasMin":%s}""".formatted(nome, ativa, antecedencias)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return UUID.fromString(JsonPath.read(resposta, "$.id"));
    }

    private ColetaBruta unicaColeta(UUID fonte) {
        var pagina =
                cenario.noClube(clube.id(), () -> coletasBrutas.listar(clube.id(), fonte, new PedidoPagina(0, 10)));
        assertThat(pagina.itens()).hasSize(1);
        return pagina.itens().getFirst();
    }

    private StatusDaColeta statusDa(UUID coleta) {
        return cenario.noClube(clube.id(), () -> coletasBrutas.porId(clube.id(), coleta))
                .map(ColetaBruta::status)
                .orElseThrow();
    }

    private long conflitosGravados() {
        return cenario.noClube(
                clube.id(), () -> jdbc.queryForObject("SELECT count(*) FROM conflito_em_revisao", Long.class));
    }

    private static void aguardar(BooleanSupplier condicao, String descricao) throws InterruptedException {
        Instant limite = Instant.now().plus(PRAZO);
        while (!condicao.getAsBoolean()) {
            if (Instant.now().isAfter(limite)) {
                throw new AssertionError("esperava: " + descricao);
            }
            Thread.sleep(50);
        }
    }
}
