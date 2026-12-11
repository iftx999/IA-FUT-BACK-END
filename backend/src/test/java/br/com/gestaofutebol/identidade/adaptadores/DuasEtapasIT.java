package br.com.gestaofutebol.identidade.adaptadores;

import static br.com.gestaofutebol.suporte.Autenticacao.bearer;
import static br.com.gestaofutebol.suporte.Autenticacao.cookieRenovacao;
import static br.com.gestaofutebol.suporte.Autenticacao.login;
import static br.com.gestaofutebol.suporte.Autenticacao.tokenDe;
import static br.com.gestaofutebol.suporte.Cenario.SENHA_PADRAO;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.identidade.aplicacao.SegundoFatorServico;
import br.com.gestaofutebol.identidade.dominio.CodigoTemporario;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.suporte.CaixaDeEmail;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Verificação em duas etapas (T041). */
@TesteDeIntegracao
@ExtendWith(OutputCaptureExtension.class)
class DuasEtapasIT {

    private static final String CAMINHO = "/api/v1/me/segundo-fator";

    @Autowired
    MockMvc mvc;

    @Autowired
    Cenario cenario;

    @Autowired
    CaixaDeEmail caixa;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    SegundoFatorServico servico;

    private Usuario gestor;
    private Usuario medico;

    private record Ativada(String segredo, List<String> codigos, String token) {}

    @BeforeEach
    void preparar() {
        gestor = cenario.novoUsuario(Perfil.GESTOR);
        medico = cenario.novoUsuario(gestor.clubeId(), Perfil.MEDICO);
    }

    @Test
    void ativarEncerraAsOutrasSessoesEOLoginPassaAPedirOCodigo(CapturedOutput log) throws Exception {
        String antiga = cookieRenovacao(login(mvc, medico.email(), SENHA_PADRAO));
        Ativada ativada = ativar(medico);

        renovar(antiga).andExpect(status().isUnauthorized());
        mvc.perform(get(CAMINHO).header("Authorization", ativada.token()))
                .andExpect(jsonPath("$.ativadoEm").isNotEmpty())
                .andExpect(jsonPath("$.obrigatorio").value(false))
                .andExpect(jsonPath("$.codigosRestantes").value(10));

        // A senha errada responde como sempre: não conta que a verificação existe.
        entrar(medico, "errada", null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.segundoFator").doesNotExist());
        var semCodigo = entrar(medico, SENHA_PADRAO, null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.segundoFator").value("EXIGIDO"))
                .andReturn();
        assertThat(semCodigo.getResponse().getHeader("Set-Cookie")).isNull();

        // O código que ativou não serve de novo.
        String usado = codigo(ativada, 0);
        liberarPasso(medico, 0);
        entrar(medico, SENHA_PADRAO, usado)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.segundoFator").value("INCORRETO"));
        String proximo = codigo(ativada, 1);
        entrar(medico, SENHA_PADRAO, proximo).andExpect(status().isOk());
        entrar(medico, SENHA_PADRAO, proximo).andExpect(status().isUnauthorized());

        assertThat(caixa.aguardar(medico.email(), 1))
                .extracting(CaixaDeEmail.Email::assunto)
                .containsExactly("Verificação em duas etapas ativada");
        assertThat(log.getAll())
                .doesNotContain(ativada.segredo())
                .doesNotContain(ativada.codigos().getFirst());
        byte[] gravado = jdbc.queryForObject(
                "select segredo from segundo_fator where usuario_id = ?", byte[].class, medico.id());
        assertThat(new String(gravado, StandardCharsets.ISO_8859_1)).doesNotContain(ativada.segredo());
    }

    @Test
    void codigoDeRecuperacaoValeUmaVezEFicaNaTrilha() throws Exception {
        Ativada ativada = ativar(medico);
        String recuperacao = ativada.codigos().getFirst();

        entrar(medico, SENHA_PADRAO, recuperacao.toLowerCase().replace("-", " "))
                .andExpect(status().isOk());
        entrar(medico, SENHA_PADRAO, recuperacao)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.segundoFator").value("INCORRETO"));
        mvc.perform(get(CAMINHO).header("Authorization", ativada.token()))
                .andExpect(jsonPath("$.codigosRestantes").value(9));
        mvc.perform(get("/api/v1/usuarios/" + medico.id() + "/historico").header("Authorization", bearer(mvc, gestor)))
                .andExpect(jsonPath("$[0].tipo").value("CODIGO_DE_RECUPERACAO_USADO"))
                .andExpect(jsonPath("$[1].tipo").value("DUAS_ETAPAS_ATIVADAS"));

        String novos = chamar(
                        ativada.token(), "codigos", codigoJson(ativada.codigos().get(1)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        List<String> lista = JsonPath.read(novos, "$.codigos");
        entrar(medico, SENHA_PADRAO, ativada.codigos().get(2)).andExpect(status().isUnauthorized());
        entrar(medico, SENHA_PADRAO, lista.getFirst()).andExpect(status().isOk());
    }

    @Test
    void codigosErradosEmExcessoPausamMesmoComSenhaNova() throws Exception {
        Ativada ativada = ativar(medico);
        for (int i = 0; i < 5; i++) {
            entrar(medico, SENHA_PADRAO, "000-00").andExpect(status().isUnauthorized());
        }
        entrar(medico, SENHA_PADRAO, codigo(ativada, 1)).andExpect(status().isTooManyRequests());

        // Trocar a senha zera a conta de senhas erradas, não a de códigos.
        mvc.perform(post("/api/v1/me/senha")
                        .header("Authorization", ativada.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                "{\"senhaAtual\":\"%s\",\"senhaNova\":\"uma frase comprida\"}".formatted(SENHA_PADRAO)))
                .andExpect(status().isOk());
        entrar(medico, "uma frase comprida", ativada.codigos().getFirst()).andExpect(status().isTooManyRequests());
    }

    @Test
    void ativarPedeASenhaEUmCodigoCerto() throws Exception {
        String token = bearer(mvc, medico);
        chamar(token, "ativar", codigoJson("123456")).andExpect(status().isConflict());
        chamar(token, "iniciar", "{\"senha\":\"errada\"}").andExpect(status().isBadRequest());
        chamar(token, "codigos", codigoJson("123456")).andExpect(status().isConflict());

        chamar(token, "iniciar", "{\"senha\":\"%s\"}".formatted(SENHA_PADRAO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.endereco")
                        .value(org.hamcrest.Matchers.startsWith("otpauth://totp/Gest%C3%A3o%20de%20Futebol:")));
        chamar(token, "ativar", codigoJson("abc")).andExpect(status().isBadRequest());
        // Começou e não confirmou: o login continua só com a senha.
        status().isOk().match(login(mvc, medico.email(), SENHA_PADRAO));
    }

    @Test
    void desativarPedeUmCodigoEAvisa() throws Exception {
        Ativada ativada = ativar(medico);
        chamar(ativada.token(), "iniciar", "{\"senha\":\"%s\"}".formatted(SENHA_PADRAO))
                .andExpect(status().isConflict());
        chamar(ativada.token(), "desativar", codigoJson("errado")).andExpect(status().isBadRequest());
        chamar(ativada.token(), "desativar", codigoJson(ativada.codigos().getFirst()))
                .andExpect(status().isNoContent());

        status().isOk().match(login(mvc, medico.email(), SENHA_PADRAO));
        assertThat(caixa.aguardar(medico.email(), 2))
                .extracting(CaixaDeEmail.Email::assunto)
                .contains("Verificação em duas etapas desativada");
    }

    @Test
    void outroGestorDoClubeRemoveEODeForaNao() throws Exception {
        Ativada ativada = ativar(medico);
        String cookie = cookieRenovacao(
                entrar(medico, SENHA_PADRAO, ativada.codigos().getFirst()).andReturn());
        Usuario deFora = cenario.novoUsuario(Perfil.GESTOR);

        remover(deFora).andExpect(status().isNotFound());
        remover(gestor)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duasEtapas").value(false));
        remover(gestor).andExpect(status().isConflict());

        renovar(cookie).andExpect(status().isUnauthorized());
        status().isOk().match(login(mvc, medico.email(), SENHA_PADRAO));
        mvc.perform(get("/api/v1/usuarios/" + medico.id() + "/historico").header("Authorization", bearer(mvc, gestor)))
                .andExpect(jsonPath("$[0].tipo").value("DUAS_ETAPAS_REMOVIDAS"))
                .andExpect(jsonPath("$[0].autor").value(gestor.nome()));
    }

    @Test
    void gestorUnicoVoltaPeloTerminal() throws Exception {
        ativar(gestor);
        assertThat(servico.removerPeloTerminal(" " + gestor.email().toUpperCase()))
                .isTrue();
        assertThat(servico.removerPeloTerminal(gestor.email())).isFalse();
        status().isOk().match(login(mvc, gestor.email(), SENHA_PADRAO));
    }

    private Ativada ativar(Usuario usuario) throws Exception {
        String token = "Bearer " + tokenDe(mvc, usuario);
        String inicio = chamar(token, "iniciar", "{\"senha\":\"%s\"}".formatted(SENHA_PADRAO))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String segredo = JsonPath.read(inicio, "$.segredo");
        String ativacao = chamar(token, "ativar", codigoJson(CodigoTemporario.codigo(segredo, passo())))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return new Ativada(
                segredo,
                JsonPath.read(ativacao, "$.codigos"),
                "Bearer " + JsonPath.read(ativacao, "$.sessao.tokenAcesso"));
    }

    private ResultActions remover(Usuario autor) throws Exception {
        return mvc.perform(post("/api/v1/usuarios/" + medico.id() + "/remover-duas-etapas")
                .header("Authorization", bearer(mvc, autor)));
    }

    private ResultActions renovar(String cookie) throws Exception {
        return mvc.perform(post("/api/v1/auth/renovar").cookie(new Cookie("gf_renovacao", cookie)));
    }

    private ResultActions chamar(String token, String acao, String corpo) throws Exception {
        return mvc.perform(post(CAMINHO + "/" + acao)
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo));
    }

    private ResultActions entrar(Usuario usuario, String senha, String codigo) throws Exception {
        String campo = codigo == null ? "" : ",\"codigo\":\"" + codigo + "\"";
        return mvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"senha\":\"%s\"%s}".formatted(usuario.email(), senha, campo)));
    }

    /** Fixa o último intervalo usado no atual, para o teste não depender da virada dos 30 segundos. */
    private void liberarPasso(Usuario usuario, int deslocamento) {
        jdbc.update(
                "update segundo_fator set ultimo_passo = ? where usuario_id = ?", passo() + deslocamento, usuario.id());
    }

    private static String codigo(Ativada ativada, int deslocamento) {
        return CodigoTemporario.codigo(ativada.segredo(), passo() + deslocamento);
    }

    private static long passo() {
        return Instant.now().getEpochSecond() / CodigoTemporario.SEGUNDOS;
    }

    private static String codigoJson(String codigo) {
        return "{\"codigo\":\"%s\"}".formatted(codigo);
    }
}
