package br.com.gestaofutebol.ingestao;

import static br.com.gestaofutebol.suporte.Autenticacao.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.ServidorDeFeeds;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Catálogo de fontes (T020): adicionar, padrões por tipo, URL conferida, quem adiciona e isolamento. */
@TesteDeIntegracao
class CatalogoDeFontesIT {

    private static final ServidorDeFeeds FEEDS = ServidorDeFeeds.compartilhado();

    @Autowired
    MockMvc mvc;

    @Autowired
    Cenario cenario;

    @Autowired
    JdbcTemplate jdbc;

    Clube clube;
    Usuario gestor;
    Usuario analista;
    Usuario comissao;

    @BeforeEach
    void preparar() {
        FEEDS.limpar();
        clube = cenario.novoClube();
        gestor = cenario.novoUsuario(clube.id(), Perfil.GESTOR);
        analista = cenario.novoUsuario(clube.id(), Perfil.ANALISTA);
        comissao = cenario.novoUsuario(clube.id(), Perfil.COMISSAO_TECNICA);
    }

    @Test
    void catalogoMostraARegraOsPadroesEOsConectores() throws Exception {
        mvc.perform(get("/api/v1/fontes/catalogo").header("Authorization", bearer(mvc, comissao)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quemAdiciona").value("GESTOR_E_ANALISTA"))
                .andExpect(jsonPath("$.podeAdicionar").value(false))
                .andExpect(jsonPath("$.tipos[?(@.tipo=='IMPRENSA')].pesoPadrao", hasItem(0.4)))
                .andExpect(jsonPath("$.tipos[?(@.tipo=='IMPRENSA')].modoFixoNaCriacao", hasItem(true)))
                .andExpect(jsonPath("$.tipos[?(@.tipo=='OFICIAL')].modoPadrao", hasItem("ALIMENTA_RELATORIO")))
                .andExpect(jsonPath("$.conectores[*].codigo", hasItem("rss")))
                .andExpect(jsonPath("$.conectores[*].codigo", hasItem("api-football")));
        mvc.perform(get("/api/v1/fontes/catalogo").header("Authorization", bearer(mvc, analista)))
                .andExpect(jsonPath("$.podeAdicionar").value(true));
    }

    @Test
    void analistaAdicionaFeedDeImprensaQueNasceSoAlertarComPesoPadraoERegistroDeQuemAdicionou() throws Exception {
        String corpo = adicionar(
                        analista,
                        "Jornal do Teste",
                        "IMPRENSA",
                        FEEDS.url("/rss/noticias.xml"),
                        "rss",
                        null,
                        "ALIMENTA_RELATORIO",
                        true)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.modoDeUso").value("SO_ALERTAR"))
                .andExpect(jsonPath("$.pesoDeConfianca").value(0.4))
                .andExpect(jsonPath("$.adicionadaPor").value(analista.nome()))
                .andExpect(jsonPath("$.adicionadaEm").isNotEmpty())
                .andReturn()
                .getResponse()
                .getContentAsString();
        UUID fonte = UUID.fromString(JsonPath.read(corpo, "$.id"));

        // Peso e modo ficam guardados e expostos; o GESTOR pode liberar o relatório depois.
        mvc.perform(put("/api/v1/fontes/" + fonte)
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo(
                                "Jornal do Teste",
                                "IMPRENSA",
                                FEEDS.url("/rss/noticias.xml"),
                                "rss",
                                "0.55",
                                "ALIMENTA_RELATORIO",
                                null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.modoDeUso").value("ALIMENTA_RELATORIO"))
                .andExpect(jsonPath("$.pesoDeConfianca").value(0.55))
                .andExpect(jsonPath("$.adicionadaPor").value(analista.nome()));
        mvc.perform(get("/api/v1/fontes").header("Authorization", bearer(mvc, gestor)))
                .andExpect(jsonPath("$.itens[0].pesoDeConfianca").value(0.55))
                .andExpect(jsonPath("$.itens[0].adicionadaPor").value(analista.nome()));
    }

    @Test
    void urlInvalidaOuNaoSuportadaERecusadaComMensagemClara() throws Exception {
        adicionar(gestor, "Sem esquema", "IMPRENSA", "jornal.com/rss", "rss", null, null, true)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("https://")));
        adicionar(gestor, "Rede interna", "DEFINIDA_PELO_CLUBE", "http://192.168.0.10/rss", "rss", null, null, true)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("interno")));
        FEEDS.responder("/pagina", 200, "text/html", "<html><body>notícias</body></html>");
        adicionar(gestor, "Página", "IMPRENSA", FEEDS.url("/pagina"), "rss", null, null, true)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("RSS ou Atom")));
        adicionar(
                        gestor,
                        "API sem liga",
                        "API_ESPORTIVA",
                        "https://v3.football.api-sports.io/fixtures",
                        "api-football",
                        null,
                        null,
                        true)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("league e season")));
        adicionar(gestor, "Sem confirmar", "IMPRENSA", FEEDS.url("/rss/noticias.xml"), "rss", null, null, false)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("direito de coletar")));
        assertThat(contarFontes()).isZero();
    }

    @Test
    void permissaoDeAdicionarSegueARegraDoClube() throws Exception {
        String feed = FEEDS.url("/rss/atom.xml");
        adicionar(comissao, "Feed 1", "IMPRENSA", feed, "rss", null, null, true).andExpect(status().isForbidden());

        regra(analista, "SO_GESTOR").andExpect(status().isForbidden());
        regra(gestor, "SO_GESTOR")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quemAdiciona").value("SO_GESTOR"));
        adicionar(analista, "Feed 2", "IMPRENSA", feed, "rss", null, null, true).andExpect(status().isForbidden());
        adicionar(gestor, "Feed 3", "IMPRENSA", feed, "rss", null, null, true).andExpect(status().isCreated());

        regra(gestor, "TODOS").andExpect(status().isOk());
        adicionar(comissao, "Feed 4", "DEFINIDA_PELO_CLUBE", feed, "rss", null, null, true)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.modoDeUso").value("SO_ALERTAR"))
                .andExpect(jsonPath("$.pesoDeConfianca").value(0.5));
        mvc.perform(get("/api/v1/fontes").header("Authorization", bearer(mvc, comissao)))
                .andExpect(status().isOk());
        assertThat(contarFontes()).isEqualTo(2);

        // A regra é do clube: o outro clube segue no padrão.
        Clube outro = cenario.novoClube();
        Usuario analistaDoOutro = cenario.novoUsuario(outro.id(), Perfil.ANALISTA);
        mvc.perform(get("/api/v1/fontes/catalogo").header("Authorization", bearer(mvc, analistaDoOutro)))
                .andExpect(jsonPath("$.quemAdiciona").value("GESTOR_E_ANALISTA"));
    }

    @Test
    void cadaClubeVeSoOSeuCatalogo() throws Exception {
        adicionar(gestor, "Feed do clube", "IMPRENSA", FEEDS.url("/rss/noticias.xml"), "rss", null, null, true)
                .andExpect(status().isCreated());
        Clube outro = cenario.novoClube();
        Usuario gestorDoOutro = cenario.novoUsuario(outro.id(), Perfil.GESTOR);
        mvc.perform(get("/api/v1/fontes").header("Authorization", bearer(mvc, gestorDoOutro)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens[*].nome", not(hasItem("Feed do clube"))));
        String id = JsonPath.read(
                mvc.perform(get("/api/v1/fontes").header("Authorization", bearer(mvc, gestor)))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.itens[0].id");
        mvc.perform(put("/api/v1/fontes/" + id)
                        .header("Authorization", bearer(mvc, gestorDoOutro))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo("Roubada", "IMPRENSA", FEEDS.url("/rss/noticias.xml"), "rss", null, null, null)))
                .andExpect(status().isNotFound());
    }

    private ResultActions adicionar(
            Usuario quem,
            String nome,
            String tipo,
            String url,
            String conector,
            String peso,
            String modo,
            boolean confirmado)
            throws Exception {
        return mvc.perform(post("/api/v1/fontes")
                .header("Authorization", bearer(mvc, quem))
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo(nome, tipo, url, conector, peso, modo, confirmado)));
    }

    private ResultActions regra(Usuario quem, String valor) throws Exception {
        return mvc.perform(put("/api/v1/fontes/catalogo/quem-adiciona")
                .header("Authorization", bearer(mvc, quem))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"quemAdiciona\":\"" + valor + "\"}"));
    }

    private static String corpo(
            String nome, String tipo, String url, String conector, String peso, String modo, Boolean confirmado) {
        return """
                {"nome":"%s","tipo":"%s","url":"%s","conector":"%s","pesoDeConfianca":%s,"modoDeUso":%s,\
                "ativa":true,"antecedenciasMin":[1440],"direitoDeColetaConfirmado":%s}""".formatted(nome, tipo, url, conector, peso, modo == null ? "null" : "\"" + modo + "\"", confirmado);
    }

    private long contarFontes() {
        return cenario.noClube(clube.id(), () -> jdbc.queryForObject("SELECT count(*) FROM fonte_dados", Long.class));
    }
}
