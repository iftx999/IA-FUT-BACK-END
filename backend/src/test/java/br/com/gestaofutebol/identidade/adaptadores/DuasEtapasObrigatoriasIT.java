package br.com.gestaofutebol.identidade.adaptadores;

import static br.com.gestaofutebol.suporte.Autenticacao.bearer;
import static br.com.gestaofutebol.suporte.Autenticacao.cookieRenovacao;
import static br.com.gestaofutebol.suporte.Autenticacao.login;
import static br.com.gestaofutebol.suporte.Cenario.SENHA_PADRAO;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.identidade.dominio.CodigoTemporario;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** Com SEGUNDO_FATOR_PERFIS=MEDICO, o médico só usa o sistema depois de ativar a verificação (T041). */
@TesteDeIntegracao
@TestPropertySource(properties = "gf.seguranca.segundo-fator.perfis-obrigatorios=MEDICO")
class DuasEtapasObrigatoriasIT {

    private static final List<String> TELAS = List.of(
            "/api/v1/atletas",
            "/api/v1/indisponibilidades",
            "/api/v1/clube",
            "/api/v1/lesoes",
            "/api/v1/notificacoes",
            "/api/v1/rota-que-nao-existe");

    @Autowired
    MockMvc mvc;

    @Autowired
    Cenario cenario;

    @Test
    void medicoSoAtivaAteAtivar() throws Exception {
        Usuario medico = cenario.novoUsuario(Perfil.MEDICO);
        var entrada = login(mvc, medico.email(), SENHA_PADRAO);
        status().isOk().match(entrada);
        String token = "Bearer " + JsonPath.read(entrada.getResponse().getContentAsString(), "$.tokenAcesso");
        // Renovar a sessão não escapa da exigência.
        var renovada = mvc.perform(
                        post("/api/v1/auth/renovar").cookie(new Cookie("gf_renovacao", cookieRenovacao(entrada))))
                .andExpect(status().isOk())
                .andReturn();
        String outro = "Bearer " + JsonPath.read(renovada.getResponse().getContentAsString(), "$.tokenAcesso");

        for (String tela : TELAS) {
            mvc.perform(get(tela).header("Authorization", token)).andExpect(status().isForbidden());
            mvc.perform(get(tela).header("Authorization", outro)).andExpect(status().isForbidden());
        }
        mvc.perform(get("/api/v1/me").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deveAtivarDuasEtapas").value(true));

        String inicio = chamar(token, "iniciar", "{\"senha\":\"%s\"}".formatted(SENHA_PADRAO));
        String codigo = CodigoTemporario.codigo(
                JsonPath.read(inicio, "$.segredo"), Instant.now().getEpochSecond() / CodigoTemporario.SEGUNDOS);
        String ativacao = chamar(token, "ativar", "{\"codigo\":\"%s\"}".formatted(codigo));
        String completo = "Bearer " + JsonPath.read(ativacao, "$.sessao.tokenAcesso");

        mvc.perform(get("/api/v1/atletas").header("Authorization", completo)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/me").header("Authorization", completo))
                .andExpect(jsonPath("$.deveAtivarDuasEtapas").value(false));
        List<String> codigos = JsonPath.read(ativacao, "$.codigos");
        mvc.perform(post("/api/v1/me/segundo-fator/desativar")
                        .header("Authorization", completo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"%s\"}".formatted(codigos.getFirst())))
                .andExpect(status().isConflict());
    }

    @Test
    void perfilSemExigenciaSegueNormal() throws Exception {
        Usuario gestor = cenario.novoUsuario(Perfil.GESTOR);
        mvc.perform(get("/api/v1/me").header("Authorization", bearer(mvc, gestor)))
                .andExpect(jsonPath("$.deveAtivarDuasEtapas").value(false));
        mvc.perform(get("/api/v1/atletas").header("Authorization", bearer(mvc, gestor)))
                .andExpect(status().isOk());
    }

    private String chamar(String token, String acao, String corpo) throws Exception {
        return mvc.perform(post("/api/v1/me/segundo-fator/" + acao)
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }
}
