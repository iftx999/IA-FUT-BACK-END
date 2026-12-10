package br.com.gestaofutebol.clube;

import static br.com.gestaofutebol.suporte.Autenticacao.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.suporte.CaixaDeImagens;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** T004: cores e escudo do clube, por clube e só pelo GESTOR. */
@TesteDeIntegracao
class ClubeTemaIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    Cenario cenario;

    Clube clube;
    Usuario gestor;

    @BeforeEach
    void preparar() {
        clube = cenario.novoClube();
        gestor = cenario.novoUsuario(clube.id(), Perfil.GESTOR);
    }

    private ResultActions cores(Usuario u, String corpo) throws Exception {
        return mvc.perform(put("/api/v1/clube/cores")
                .header("Authorization", bearer(mvc, u))
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo));
    }

    private ResultActions enviar(Usuario u, byte[] conteudo, String tipoDeclarado) throws Exception {
        var arquivo = new MockMultipartFile("arquivo", "escudo", tipoDeclarado, conteudo);
        return mvc.perform(multipart(HttpMethod.PUT, "/api/v1/clube/escudo")
                .file(arquivo)
                .header("Authorization", bearer(mvc, u)));
    }

    @Test
    void cadaClubeVeAsSuasCores() throws Exception {
        cores(gestor, "{\"corPrimaria\":\"#c62828\",\"corSecundaria\":\"#FFD600\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.corPrimaria").value("#C62828"))
                .andExpect(jsonPath("$.corSecundaria").value("#FFD600"));
        Usuario analista = cenario.novoUsuario(clube.id(), Perfil.ANALISTA);
        mvc.perform(get("/api/v1/clube").header("Authorization", bearer(mvc, analista)))
                .andExpect(jsonPath("$.corPrimaria").value("#C62828"));

        Clube outro = cenario.novoClube();
        Usuario gestorDoOutro = cenario.novoUsuario(outro.id(), Perfil.GESTOR);
        cores(gestorDoOutro, "{\"corPrimaria\":\"#0D47A1\"}").andExpect(status().isOk());
        mvc.perform(get("/api/v1/clube").header("Authorization", bearer(mvc, gestorDoOutro)))
                .andExpect(jsonPath("$.corPrimaria").value("#0D47A1"))
                .andExpect(jsonPath("$.corSecundaria").isEmpty());
        mvc.perform(get("/api/v1/clube").header("Authorization", bearer(mvc, gestor)))
                .andExpect(jsonPath("$.corPrimaria").value("#C62828"));

        cores(gestor, "{}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.corPrimaria").isEmpty());
        cores(gestor, "{\"corPrimaria\":\"vermelho\"}").andExpect(status().isBadRequest());
        cores(gestor, "{\"corSecundaria\":\"#FFFFFF\"}").andExpect(status().isBadRequest());
        cores(analista, "{\"corPrimaria\":\"#000000\"}").andExpect(status().isForbidden());
    }

    @Test
    void escudoEnviadoLidoETrocado() throws Exception {
        Usuario medico = cenario.novoUsuario(clube.id(), Perfil.MEDICO);
        mvc.perform(get("/api/v1/clube/escudo").header("Authorization", bearer(mvc, medico)))
                .andExpect(status().isNotFound());

        String quando = enviar(gestor, CaixaDeImagens.PNG, "image/png")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.escudoAtualizadoEm").isNotEmpty())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(quando).contains("escudoAtualizadoEm");

        mvc.perform(get("/api/v1/clube/escudo").header("Authorization", bearer(mvc, medico)))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(content().bytes(CaixaDeImagens.PNG));

        // Outro clube não enxerga o escudo deste.
        Usuario deFora = cenario.novoUsuario(cenario.novoClube().id(), Perfil.GESTOR);
        mvc.perform(get("/api/v1/clube/escudo").header("Authorization", bearer(mvc, deFora)))
                .andExpect(status().isNotFound());

        mvc.perform(delete("/api/v1/clube/escudo").header("Authorization", bearer(mvc, medico)))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/clube/escudo").header("Authorization", bearer(mvc, gestor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.escudoAtualizadoEm").isEmpty());
    }

    @Test
    void uploadRecusaTipoOuTamanhoInvalido() throws Exception {
        enviar(gestor, CaixaDeImagens.GIF, "image/gif")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("o escudo precisa ser uma imagem PNG, JPEG ou WebP"));
        // Diz ser PNG, mas é SVG com script.
        enviar(gestor, CaixaDeImagens.SVG, "image/png").andExpect(status().isBadRequest());
        enviar(gestor, CaixaDeImagens.pngDeTamanho(512 * 1024 + 1), "image/png")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("o escudo pode ter até 512 KB; reduza a imagem e tente de novo"));
        Usuario comissao = cenario.novoUsuario(clube.id(), Perfil.COMISSAO_TECNICA);
        enviar(comissao, CaixaDeImagens.PNG, "image/png").andExpect(status().isForbidden());
    }
}
