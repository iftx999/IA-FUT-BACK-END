package br.com.gestaofutebol.elenco;

import static br.com.gestaofutebol.suporte.Autenticacao.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Posicao;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@TesteDeIntegracao
class ElencoIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    Cenario cenario;

    Clube clube;
    String gestor;
    String comissao;
    Atleta joao;
    Atleta alvaro;
    Atleta bruno;

    @BeforeEach
    void elenco() throws Exception {
        clube = cenario.novoClube();
        gestor = bearer(mvc, cenario.novoUsuario(clube.id(), Perfil.GESTOR));
        comissao = bearer(mvc, cenario.novoUsuario(clube.id(), Perfil.COMISSAO_TECNICA));
        joao = cenario.novoAtleta(clube.id(), "João Pedro", Posicao.VOLANTE);
        alvaro = cenario.novoAtleta(clube.id(), "Álvaro Gonçalves", Posicao.ZAGUEIRO);
        bruno = cenario.novoAtleta(clube.id(), "Bruno Lima", Posicao.ZAGUEIRO);
    }

    private static String json(String nome, String posicao, String nascimento) {
        return "{\"nome\":\"%s\",\"posicao\":\"%s\",\"dataNascimento\":\"%s\"}".formatted(nome, posicao, nascimento);
    }

    @Test
    void cadastraConsultaEEditaAtleta() throws Exception {
        var criado = mvc.perform(post("/api/v1/atletas")
                        .header("Authorization", gestor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("  Carlos   Souza ", "GOLEIRO", "1998-07-15")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/v1/atletas/")))
                .andExpect(jsonPath("$.nome").value("Carlos Souza"))
                .andExpect(jsonPath("$.status").value("APTO"))
                .andExpect(jsonPath("$.ativo").value(true))
                .andReturn();
        String id = JsonPath.read(criado.getResponse().getContentAsString(), "$.id");

        mvc.perform(put("/api/v1/atletas/" + id)
                        .header("Authorization", gestor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("Carlos Souza", "CENTROAVANTE", "1998-07-15")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.posicao").value("CENTROAVANTE"));

        mvc.perform(get("/api/v1/atletas/" + id).header("Authorization", comissao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.posicao").value("CENTROAVANTE"))
                .andExpect(jsonPath("$.contrato").doesNotExist());
    }

    @Test
    void validaEntrada() throws Exception {
        String amanha = LocalDate.now().plusDays(2).toString();
        for (String corpo : new String[] {
            json(" ", "GOLEIRO", "2000-01-01"), json("Ok", "LIBERO", "2000-01-01"), json("Ok", "GOLEIRO", amanha), "{}"
        }) {
            mvc.perform(post("/api/v1/atletas")
                            .header("Authorization", gestor)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(corpo))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void buscaPorNomeSemAcentoEFiltraPorPosicaoEStatus() throws Exception {
        mvc.perform(get("/api/v1/atletas?nome=alvaro").header("Authorization", comissao))
                .andExpect(jsonPath("$.totalItens").value(1))
                .andExpect(jsonPath("$.itens[0].nome").value("Álvaro Gonçalves"));
        mvc.perform(get("/api/v1/atletas?nome=JOÃO").header("Authorization", comissao))
                .andExpect(jsonPath("$.totalItens").value(1));
        mvc.perform(get("/api/v1/atletas?nome=%25").header("Authorization", comissao))
                .andExpect(jsonPath("$.totalItens").value(0));
        mvc.perform(get("/api/v1/atletas?posicao=ZAGUEIRO").header("Authorization", comissao))
                .andExpect(jsonPath("$.totalItens").value(2))
                .andExpect(jsonPath("$.itens[0].nome").value("Álvaro Gonçalves"))
                .andExpect(jsonPath("$.itens[1].nome").value("Bruno Lima"));
        mvc.perform(get("/api/v1/atletas?status=APTO&posicao=ZAGUEIRO&nome=bru").header("Authorization", comissao))
                .andExpect(jsonPath("$.totalItens").value(1));
        mvc.perform(get("/api/v1/atletas?status=LESIONADO").header("Authorization", comissao))
                .andExpect(jsonPath("$.totalItens").value(0));
        mvc.perform(get("/api/v1/atletas?posicao=LIBERO").header("Authorization", comissao))
                .andExpect(status().isBadRequest());
    }

    @Test
    void paginacao() throws Exception {
        mvc.perform(get("/api/v1/atletas?tamanho=2&pagina=1").header("Authorization", comissao))
                .andExpect(jsonPath("$.totalItens").value(3))
                .andExpect(jsonPath("$.totalPaginas").value(2))
                .andExpect(jsonPath("$.itens.length()").value(1))
                .andExpect(jsonPath("$.itens[0].nome").value("João Pedro"));
    }

    @Test
    void inativarTiraDaListaAtivaSemPerderOAtleta() throws Exception {
        mvc.perform(post("/api/v1/atletas/" + bruno.id() + "/inativar").header("Authorization", gestor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(false));

        mvc.perform(get("/api/v1/atletas").header("Authorization", comissao))
                .andExpect(jsonPath("$.totalItens").value(2));
        mvc.perform(get("/api/v1/atletas?ativo=false").header("Authorization", comissao))
                .andExpect(jsonPath("$.totalItens").value(1))
                .andExpect(jsonPath("$.itens[0].id").value(bruno.id().toString()));
        mvc.perform(get("/api/v1/atletas/" + bruno.id()).header("Authorization", comissao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(false));

        mvc.perform(post("/api/v1/atletas/" + bruno.id() + "/reativar").header("Authorization", gestor))
                .andExpect(jsonPath("$.ativo").value(true));
        mvc.perform(get("/api/v1/atletas").header("Authorization", comissao))
                .andExpect(jsonPath("$.totalItens").value(3));
    }

    @Test
    void contratoSoParaGestor() throws Exception {
        String caminho = "/api/v1/atletas/" + joao.id() + "/contrato";
        mvc.perform(get(caminho).header("Authorization", gestor)).andExpect(status().isNotFound());

        mvc.perform(put(caminho)
                        .header("Authorization", gestor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inicio\":\"2026-01-01\",\"fim\":\"2028-12-31\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fim").value("2028-12-31"));
        mvc.perform(put(caminho)
                        .header("Authorization", gestor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inicio\":\"2026-01-01\",\"fim\":\"2029-06-30\"}"))
                .andExpect(jsonPath("$.fim").value("2029-06-30"));
        mvc.perform(get(caminho).header("Authorization", gestor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inicio").value("2026-01-01"));

        mvc.perform(get(caminho).header("Authorization", comissao)).andExpect(status().isForbidden());
        mvc.perform(put(caminho)
                        .header("Authorization", comissao)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inicio\":\"2026-01-01\",\"fim\":\"2028-12-31\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void contratoComFimAntesDoInicioDevolve400() throws Exception {
        mvc.perform(put("/api/v1/atletas/" + joao.id() + "/contrato")
                        .header("Authorization", gestor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inicio\":\"2027-01-01\",\"fim\":\"2026-12-31\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void nenhumaRespostaDoElencoCarregaDadosDeContrato() throws Exception {
        cenario.novoContrato(joao, LocalDate.of(2026, 1, 1), LocalDate.of(2030, 12, 31));
        for (String token : new String[] {gestor, comissao}) {
            String lista = mvc.perform(get("/api/v1/atletas").header("Authorization", token))
                    .andReturn()
                    .getResponse()
                    .getContentAsString();
            String detalhe = mvc.perform(get("/api/v1/atletas/" + joao.id()).header("Authorization", token))
                    .andReturn()
                    .getResponse()
                    .getContentAsString();
            assertThat(lista + detalhe).doesNotContain("2030-12-31", "contrato", "inicio", "fim");
        }
    }

    @Test
    void outroClubeNaoVeNemAlteraOElenco() throws Exception {
        Clube outro = cenario.novoClube();
        String gestorDeFora = bearer(mvc, cenario.novoUsuario(outro.id(), Perfil.GESTOR));
        cenario.novoContrato(joao, LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1));

        mvc.perform(get("/api/v1/atletas").header("Authorization", gestorDeFora))
                .andExpect(jsonPath("$.totalItens").value(0));
        mvc.perform(get("/api/v1/atletas/" + joao.id()).header("Authorization", gestorDeFora))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/v1/atletas/" + joao.id())
                        .header("Authorization", gestorDeFora)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("Invasor", "GOLEIRO", "2000-01-01")))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/atletas/" + joao.id() + "/inativar").header("Authorization", gestorDeFora))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/atletas/" + joao.id() + "/contrato").header("Authorization", gestorDeFora))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/v1/atletas/" + joao.id() + "/contrato")
                        .header("Authorization", gestorDeFora)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inicio\":\"2026-01-01\",\"fim\":\"2026-02-01\"}"))
                .andExpect(status().isNotFound());

        mvc.perform(get("/api/v1/atletas/" + joao.id()).header("Authorization", gestor))
                .andExpect(jsonPath("$.nome").value("João Pedro"))
                .andExpect(jsonPath("$.ativo").value(true));
    }
}
