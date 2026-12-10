package br.com.gestaofutebol.identidade.adaptadores;

import static br.com.gestaofutebol.suporte.Autenticacao.cookieRenovacao;
import static br.com.gestaofutebol.suporte.Autenticacao.login;
import static br.com.gestaofutebol.suporte.Cenario.SENHA_PADRAO;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@TesteDeIntegracao
@ExtendWith(OutputCaptureExtension.class)
class AutenticacaoIT {

    private static final String COOKIE = "gf_renovacao";

    @Autowired
    MockMvc mvc;

    @Autowired
    Cenario cenario;

    @Autowired
    JwtEncoder codificadorJwt;

    @Autowired
    JdbcTemplate jdbc;

    private Usuario usuario;

    @BeforeEach
    void preparar() {
        usuario = cenario.novoUsuario(Perfil.COMISSAO_TECNICA);
    }

    @Test
    void loginValidoDevolveTokenECookieSeguro() throws Exception {
        MvcResult r = login(mvc, usuario.email().toUpperCase(), SENHA_PADRAO);

        status().isOk().match(r);
        header().string("Cache-Control", "no-store").match(r);
        jsonPath("$.tipo").value("Bearer").match(r);
        jsonPath("$.expiraEmSegundos").value(900).match(r);
        assertThat(r.getResponse().getHeader("Set-Cookie"))
                .contains(COOKIE + "=", "HttpOnly", "SameSite=Strict", "Path=/api/v1/auth", "Secure");

        String token = JsonPath.read(r.getResponse().getContentAsString(), "$.tokenAcesso");
        mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(usuario.id().toString()))
                .andExpect(jsonPath("$.email").value(usuario.email()))
                .andExpect(jsonPath("$.perfil").value("COMISSAO_TECNICA"))
                .andExpect(jsonPath("$.clubeId").doesNotExist())
                .andExpect(jsonPath("$.senhaHash").doesNotExist());
    }

    @Test
    void credencialErradaNaoRevelaQualCampoFalhou() throws Exception {
        MvcResult senhaErrada = login(mvc, usuario.email(), "outra-senha");
        MvcResult emailInexistente = login(mvc, "ninguem-" + UUID.randomUUID() + "@teste.dev", SENHA_PADRAO);

        for (MvcResult r : new MvcResult[] {senhaErrada, emailInexistente}) {
            status().isUnauthorized().match(r);
            jsonPath("$.detail").value("E-mail ou senha inválidos.").match(r);
            assertThat(r.getResponse().getHeader("Set-Cookie")).isNull();
        }
        assertThat(senhaErrada.getResponse().getContentAsString())
                .isEqualTo(emailInexistente.getResponse().getContentAsString());
    }

    @Test
    void usuarioInativoNaoEntra() throws Exception {
        cenario.salvar(usuario.desativado());
        status().isUnauthorized().match(login(mvc, usuario.email(), SENHA_PADRAO));
    }

    @Test
    void requisicaoInvalidaDevolve400SemEcoarASenha() throws Exception {
        String senhaLonga = "x".repeat(73);
        mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nao-e-email\",\"senha\":\"" + senhaLonga + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(r -> assertThat(r.getResponse().getContentAsString()).doesNotContain(senhaLonga));
    }

    @Test
    void senhasFicamArmazenadasSoComoHash() {
        String hash = cenario.noClube(
                usuario.clubeId(),
                () -> jdbc.queryForObject("select senha_hash from usuario where id = ?", String.class, usuario.id()));
        assertThat(hash).startsWith("{bcrypt}$2").doesNotContain(SENHA_PADRAO);
        Integer emClaro = cenario.noClube(
                usuario.clubeId(),
                () -> jdbc.queryForObject(
                        "select count(*) from usuario where senha_hash like ?",
                        Integer.class,
                        "%" + SENHA_PADRAO + "%"));
        assertThat(emClaro).isZero();
    }

    @Test
    void senhaNuncaApareceNosLogs(CapturedOutput saida) throws Exception {
        String senhaSecreta = "Senha-Secreta-" + UUID.randomUUID();
        login(mvc, usuario.email(), senhaSecreta);
        mvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"x\",\"senha\":\"" + senhaSecreta + "\"}"));
        assertThat(saida.getAll()).doesNotContain(senhaSecreta);
    }

    @Test
    void renovarTrocaOCookieEReusoDerrubaASessao() throws Exception {
        String primeiro = cookieRenovacao(login(mvc, usuario.email(), SENHA_PADRAO));

        MvcResult renovado = mvc.perform(post("/api/v1/auth/renovar").cookie(new Cookie(COOKIE, primeiro)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenAcesso").isNotEmpty())
                .andReturn();
        String segundo = cookieRenovacao(renovado);
        assertThat(segundo).isNotBlank().isNotEqualTo(primeiro);

        mvc.perform(post("/api/v1/auth/renovar").cookie(new Cookie(COOKIE, primeiro)))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/renovar").cookie(new Cookie(COOKIE, segundo)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void renovarSemCookieDevolve401() throws Exception {
        mvc.perform(post("/api/v1/auth/renovar")).andExpect(status().isUnauthorized());
    }

    @Test
    void sairRevogaASessaoEApagaOCookie() throws Exception {
        String cookie = cookieRenovacao(login(mvc, usuario.email(), SENHA_PADRAO));

        mvc.perform(post("/api/v1/auth/sair").cookie(new Cookie(COOKIE, cookie)))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("Max-Age=0")));
        mvc.perform(post("/api/v1/auth/renovar").cookie(new Cookie(COOKIE, cookie)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenExpiradoEhRejeitado() throws Exception {
        Instant emitido = Instant.now().minus(1, ChronoUnit.HOURS);
        String expirado = emitir(emitido, emitido.plus(15, ChronoUnit.MINUTES), "gestao-futebol");
        mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + expirado))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", org.hamcrest.Matchers.startsWith("Bearer")))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void tokenAdulteradoOuDeOutroEmissorEhRejeitado() throws Exception {
        Instant agora = Instant.now();
        String valido = emitir(agora, agora.plus(5, ChronoUnit.MINUTES), "gestao-futebol");
        String outroEmissor = emitir(agora, agora.plus(5, ChronoUnit.MINUTES), "outro-sistema");
        String adulterado = valido.substring(0, valido.length() - 4) + "AAAA";

        mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + valido))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + outroEmissor))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + adulterado))
                .andExpect(status().isUnauthorized());
    }

    private String emitir(Instant emitidoEm, Instant expiraEm, String emissor) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(emissor)
                .subject(usuario.id().toString())
                .issuedAt(emitidoEm)
                .expiresAt(expiraEm)
                .claim("perfil", usuario.perfil().name())
                .claim("clube", usuario.clubeId().toString())
                .build();
        return codificadorJwt
                .encode(JwtEncoderParameters.from(
                        JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
