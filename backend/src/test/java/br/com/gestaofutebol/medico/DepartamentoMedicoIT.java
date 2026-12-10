package br.com.gestaofutebol.medico;

import static br.com.gestaofutebol.suporte.Autenticacao.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.compartilhado.aplicacao.Calendario;
import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Posicao;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** T008: lesões e tratamentos com acesso só do MEDICO, auditoria de leitura e status do atleta. */
@TesteDeIntegracao
@ExtendWith(OutputCaptureExtension.class)
class DepartamentoMedicoIT {

    /** Texto clínico marcado, para procurar vazamentos em respostas e logs. */
    private static final String DIAGNOSTICO = "Ruptura parcial do ligamento XYZ-" + UUID.randomUUID();

    private static final LocalDate HOJE = LocalDate.now(Calendario.FUSO);

    @Autowired
    MockMvc mvc;

    @Autowired
    Cenario cenario;

    Clube clube;
    Usuario medicoUsuario;
    String medico;
    String gestor;
    String comissao;
    Atleta joao;

    @BeforeEach
    void preparar() throws Exception {
        clube = cenario.novoClube();
        medicoUsuario = cenario.novoUsuario(clube.id(), Perfil.MEDICO);
        medico = bearer(mvc, medicoUsuario);
        gestor = bearer(mvc, cenario.novoUsuario(clube.id(), Perfil.GESTOR));
        comissao = bearer(mvc, cenario.novoUsuario(clube.id(), Perfil.COMISSAO_TECNICA));
        joao = cenario.novoAtleta(clube.id(), "João Pedro", Posicao.VOLANTE);
    }

    private ResultActions registrar(String token, Atleta atleta, String previsao) throws Exception {
        String corpo = "{\"tipo\":\"%s\",\"data\":\"%s\"%s}"
                .formatted(
                        DIAGNOSTICO,
                        HOJE.minusDays(2),
                        previsao == null ? "" : ",\"previsaoRetorno\":\"" + previsao + "\"");
        return mvc.perform(post("/api/v1/atletas/" + atleta.id() + "/lesoes")
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo));
    }

    private String registrarComoMedico(String previsao) throws Exception {
        String json = registrar(medico, joao, previsao)
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(json, "$.id");
    }

    private void mudar(String lesaoId, String situacao) throws Exception {
        mvc.perform(put("/api/v1/lesoes/" + lesaoId + "/situacao")
                        .header("Authorization", medico)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"situacao\":\"" + situacao + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value(situacao));
    }

    private void statusDoAtleta(String esperado) throws Exception {
        mvc.perform(get("/api/v1/atletas/" + joao.id()).header("Authorization", gestor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(esperado));
    }

    @Test
    void cicloDaLesaoMudaOStatusDoAtleta() throws Exception {
        String lesao = registrarComoMedico(HOJE.plusDays(20).toString());
        statusDoAtleta("LESIONADO");

        mudar(lesao, "EM_RETORNO");
        statusDoAtleta("EM_RETORNO");

        mudar(lesao, "LIBERADA");
        statusDoAtleta("APTO");
        mvc.perform(get("/api/v1/lesoes/" + lesao).header("Authorization", medico))
                .andExpect(jsonPath("$.liberadaEm").value(HOJE.toString()));

        // Alta é final: recaída é lesão nova.
        mvc.perform(put("/api/v1/lesoes/" + lesao + "/situacao")
                        .header("Authorization", medico)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"situacao\":\"ATIVA\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void tratamentoEntraNoDetalheEPodeSerEncerrado() throws Exception {
        String lesao = registrarComoMedico(null);
        String json = mvc.perform(post("/api/v1/lesoes/" + lesao + "/tratamentos")
                        .header("Authorization", medico)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                "{\"protocolo\":\"Fisioterapia diária\",\"inicio\":\"%s\",\"responsavel\":\"Dra. Ana\"}"
                                        .formatted(HOJE.minusDays(1))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tratamentos", hasSize(1)))
                .andExpect(jsonPath("$.tratamentos[0].fim").doesNotExist())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String tratamento = JsonPath.read(json, "$.tratamentos[0].id");

        mvc.perform(put("/api/v1/tratamentos/" + tratamento)
                        .header("Authorization", medico)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(("{\"protocolo\":\"Fisioterapia diária\",\"inicio\":\"%s\",\"fim\":\"%s\","
                                        + "\"responsavel\":\"Dra. Ana\"}")
                                .formatted(HOJE.minusDays(1), HOJE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tratamentos[0].fim").value(HOJE.toString()));

        // Antes da lesão, não.
        mvc.perform(post("/api/v1/lesoes/" + lesao + "/tratamentos")
                        .header("Authorization", medico)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"protocolo\":\"Gelo\",\"inicio\":\"%s\",\"responsavel\":\"Dr. B\"}"
                                .formatted(HOJE.minusDays(30))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void naoMedicoRecebe403NoDetalheEVeSoStatusEPrevisao() throws Exception {
        String lesao = registrarComoMedico(HOJE.plusDays(15).toString());
        for (String token : new String[] {gestor, comissao}) {
            mvc.perform(get("/api/v1/lesoes/" + lesao).header("Authorization", token))
                    .andExpect(status().isForbidden());
            mvc.perform(get("/api/v1/lesoes").header("Authorization", token)).andExpect(status().isForbidden());
            mvc.perform(get("/api/v1/atletas/" + joao.id() + "/lesoes").header("Authorization", token))
                    .andExpect(status().isForbidden());
            registrar(token, joao, null).andExpect(status().isForbidden());
        }

        mvc.perform(get("/api/v1/indisponibilidades").header("Authorization", comissao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens[0].atleta.nome").value("João Pedro"))
                .andExpect(jsonPath("$.itens[0].status").value("LESIONADO"))
                .andExpect(jsonPath("$.itens[0].previsaoRetorno")
                        .value(HOJE.plusDays(15).toString()))
                .andExpect(jsonPath("$.itens[0].tipo").doesNotExist());
    }

    @Test
    void cadaLeituraDoDetalheGeraAuditoriaConsultavel() throws Exception {
        String lesao = registrarComoMedico(null);
        // Escrita não é leitura: nada na trilha ainda.
        mvc.perform(get("/api/v1/acessos-dado-medico").header("Authorization", gestor))
                .andExpect(jsonPath("$.totalItens").value(0));

        mvc.perform(get("/api/v1/lesoes/" + lesao).header("Authorization", medico))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/lesoes").header("Authorization", medico))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(1)));
        mvc.perform(get("/api/v1/atletas/" + joao.id() + "/lesoes").header("Authorization", medico))
                .andExpect(status().isOk());
        // Tentativa negada não lê nada, então não entra.
        mvc.perform(get("/api/v1/lesoes/" + lesao).header("Authorization", comissao))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/v1/acessos-dado-medico?atletaId=" + joao.id()).header("Authorization", gestor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItens").value(3))
                .andExpect(jsonPath("$.itens[0].usuarioId")
                        .value(medicoUsuario.id().toString()))
                .andExpect(jsonPath("$.itens[0].usuarioNome").value(medicoUsuario.nome()))
                .andExpect(jsonPath("$.itens[0].atletaNome").value("João Pedro"))
                .andExpect(jsonPath("$.itens[0].acessadoEm").exists());
        mvc.perform(get("/api/v1/acessos-dado-medico").header("Authorization", comissao))
                .andExpect(status().isForbidden());
    }

    @Test
    void dadoClinicoNaoVazaParaOutrosEndpointsNemLogsNemCache(CapturedOutput saida) throws Exception {
        String lesao = registrarComoMedico(HOJE.plusDays(10).toString());
        mvc.perform(get("/api/v1/lesoes/" + lesao).header("Authorization", medico))
                .andExpect(header().string("Cache-Control", containsString("no-store")));

        for (String caminho : new String[] {
            "/api/v1/atletas", "/api/v1/atletas/" + joao.id(), "/api/v1/indisponibilidades", "/api/v1/disciplina"
        }) {
            String corpo = mvc.perform(get(caminho).header("Authorization", medico))
                    .andExpect(status().isOk())
                    .andReturn()
                    .getResponse()
                    .getContentAsString();
            assertThat(corpo).as(caminho).doesNotContain(DIAGNOSTICO);
        }
        // Erro de validação também não ecoa o conteúdo clínico.
        mvc.perform(put("/api/v1/lesoes/" + lesao)
                        .header("Authorization", medico)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"%s\",\"data\":\"%s\"}".formatted(DIAGNOSTICO, HOJE.plusDays(3))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("a data da lesão não pode estar no futuro"));

        assertThat(saida.getAll()).doesNotContain(DIAGNOSTICO);
    }

    @Test
    void isolamentoPorClube() throws Exception {
        String lesao = registrarComoMedico(null);
        Clube outro = cenario.novoClube();
        String medicoDeFora = bearer(mvc, cenario.novoUsuario(outro.id(), Perfil.MEDICO));

        mvc.perform(get("/api/v1/lesoes/" + lesao).header("Authorization", medicoDeFora))
                .andExpect(status().isNotFound());
        registrar(medicoDeFora, joao, null).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/lesoes").header("Authorization", medicoDeFora))
                .andExpect(jsonPath("$.totalItens").value(0));
        mvc.perform(get("/api/v1/indisponibilidades").header("Authorization", medicoDeFora))
                .andExpect(jsonPath("$.totalItens").value(0));
    }

    @Test
    void atletaInativoSaiDosIndisponiveisENaoRecebeLesaoNova() throws Exception {
        registrarComoMedico(null);
        statusDoAtleta("LESIONADO");
        mvc.perform(post("/api/v1/atletas/" + joao.id() + "/inativar").header("Authorization", gestor))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/indisponibilidades").header("Authorization", gestor))
                .andExpect(jsonPath("$.totalItens").value(0));
        // Atleta inativo não recebe lesão nova.
        registrar(medico, joao, null).andExpect(status().isBadRequest());
    }
}
