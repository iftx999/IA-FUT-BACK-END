package br.com.gestaofutebol.identidade.adaptadores;

import static br.com.gestaofutebol.suporte.Autenticacao.bearer;
import static br.com.gestaofutebol.suporte.Autenticacao.cookieRenovacao;
import static br.com.gestaofutebol.suporte.Autenticacao.login;
import static br.com.gestaofutebol.suporte.Cenario.SENHA_PADRAO;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.identidade.aplicacao.GestaoDeUsuarios;
import br.com.gestaofutebol.identidade.aplicacao.LimpezaDeAcessos;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.suporte.CaixaDeEmail;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Convite, gestão dos usuários, troca e recuperação de senha (T037). */
@TesteDeIntegracao
@ExtendWith(OutputCaptureExtension.class)
class GestaoDeUsuariosIT {

    private static final String SENHA_NOVA = "uma frase comprida";

    @Autowired
    MockMvc mvc;

    @Autowired
    Cenario cenario;

    @Autowired
    CaixaDeEmail caixa;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    GestaoDeUsuarios gestao;

    @Autowired
    LimpezaDeAcessos limpeza;

    private Usuario gestor;

    @BeforeEach
    void preparar() {
        gestor = cenario.novoUsuario(Perfil.GESTOR);
    }

    @Test
    void gestorConvidaEAPessoaEntraComOPerfilCerto(CapturedOutput log) throws Exception {
        String email = novoEmail();
        String resposta = convidar(gestor, email, Perfil.MEDICO)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.emailEnviado").value(true))
                .andExpect(jsonPath("$.usuario.situacao").value("CONVIDADO"))
                .andExpect(jsonPath("$.usuario.conviteVenceEm").isNotEmpty())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String token = tokenDoEmail(email, 1);
        assertThat(resposta).doesNotContain(token);
        assertThat(jdbc.queryForObject("select count(*) from token_de_senha where hash = ?", Integer.class, token))
                .as("só o hash fica no banco")
                .isZero();
        comToken("link", token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("CONVITE"))
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.clube").isNotEmpty());

        definir(token, "curta").andExpect(status().isBadRequest());
        definir(token, SENHA_NOVA).andExpect(status().isNoContent());

        var entrada = login(mvc, email, SENHA_NOVA);
        status().isOk().match(entrada);
        String acesso = JsonPath.read(entrada.getResponse().getContentAsString(), "$.tokenAcesso");
        mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + acesso))
                .andExpect(jsonPath("$.perfil").value("MEDICO"));

        comToken("link", token).andExpect(status().isGone());
        definir(token, "outra frase comprida").andExpect(status().isGone());
        assertThat(log.getAll())
                .doesNotContain(token)
                .doesNotContain(SENHA_NOVA)
                .doesNotContain(email);
    }

    @Test
    void conviteReenviadoSubstituiOAnteriorEConviteVencidoNaoVale() throws Exception {
        String email = novoEmail();
        String id = idDe(convidar(gestor, email, Perfil.ANALISTA), "$.usuario.id");
        String primeiro = tokenDoEmail(email, 1);

        agir(gestor, id, "convite")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailEnviado").value(true));
        String segundo = tokenDoEmail(email, 2, primeiro);

        definir(primeiro, SENHA_NOVA).andExpect(status().isGone());
        comToken("link", segundo).andExpect(status().isOk());
        jdbc.update("update token_de_senha set expira_em = now() - interval '1 minute' where usuario_id = ?::uuid", id);
        definir(segundo, SENHA_NOVA).andExpect(status().isGone());
    }

    @Test
    void cancelarOConviteMataOLinkEReativarMandaOutro() throws Exception {
        String email = novoEmail();
        String id = idDe(convidar(gestor, email, Perfil.ANALISTA), "$.usuario.id");
        String primeiro = tokenDoEmail(email, 1);

        agir(gestor, id, "desativar").andExpect(jsonPath("$.situacao").value("INATIVO"));
        definir(primeiro, SENHA_NOVA).andExpect(status().isGone());
        agir(gestor, id, "convite").andExpect(status().isConflict());

        agir(gestor, id, "reativar")
                .andExpect(jsonPath("$.usuario.situacao").value("CONVIDADO"))
                .andExpect(jsonPath("$.emailEnviado").value(true));
        definir(tokenDoEmail(email, 2, primeiro), SENHA_NOVA).andExpect(status().isNoContent());
    }

    @Test
    void desativadoNaoEntraNemRenovaEVoltaComAMesmaSenha() throws Exception {
        Usuario ana = cenario.novoUsuario(gestor.clubeId(), Perfil.COMISSAO_TECNICA);
        var sessao = login(mvc, ana.email(), SENHA_PADRAO);

        agir(gestor, ana.id(), "desativar").andExpect(status().isOk());

        status().isUnauthorized().match(login(mvc, ana.email(), SENHA_PADRAO));
        mvc.perform(post("/api/v1/auth/renovar").cookie(new Cookie("gf_renovacao", cookieRenovacao(sessao))))
                .andExpect(status().isUnauthorized());

        agir(gestor, ana.id(), "reativar")
                .andExpect(jsonPath("$.usuario.situacao").value("ATIVO"))
                .andExpect(jsonPath("$.emailEnviado").value(false));
        agir(gestor, ana.id(), "reativar").andExpect(status().isConflict());
        status().isOk().match(login(mvc, ana.email(), SENHA_PADRAO));
    }

    @Test
    void mudarPerfilEncerraAsSessoesEFicaNaTrilha() throws Exception {
        Usuario ana = cenario.novoUsuario(gestor.clubeId(), Perfil.COMISSAO_TECNICA);
        var sessao = login(mvc, ana.email(), SENHA_PADRAO);

        atualizar(gestor, ana.id(), "Ana Lima", Perfil.ANALISTA)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Ana Lima"))
                .andExpect(jsonPath("$.perfil").value("ANALISTA"));

        mvc.perform(post("/api/v1/auth/renovar").cookie(new Cookie("gf_renovacao", cookieRenovacao(sessao))))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/usuarios/" + ana.id() + "/historico").header("Authorization", bearer(mvc, gestor)))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(
                        jsonPath("$[?(@.tipo=='PERFIL_ALTERADO')].perfilAntes").value("COMISSAO_TECNICA"))
                .andExpect(
                        jsonPath("$[?(@.tipo=='PERFIL_ALTERADO')].perfilDepois").value("ANALISTA"))
                .andExpect(jsonPath("$[?(@.tipo=='NOME_ALTERADO')].autor").value(gestor.nome()));
    }

    @Test
    void gestorNaoMexeNoProprioAcesso() throws Exception {
        agir(gestor, gestor.id(), "desativar").andExpect(status().isConflict());
        atualizar(gestor, gestor.id(), gestor.nome(), Perfil.ANALISTA).andExpect(status().isConflict());
        atualizar(gestor, gestor.id(), "Nome Novo", Perfil.GESTOR).andExpect(status().isOk());
    }

    @Test
    void doisGestoresSeDesativandoAoMesmoTempoDeixamUm() throws Exception {
        for (int rodada = 0; rodada < 5; rodada++) {
            Usuario a = cenario.novoUsuario(Perfil.GESTOR);
            Usuario b = cenario.novoUsuario(a.clubeId(), Perfil.GESTOR);
            CountDownLatch largada = new CountDownLatch(1);
            try (var executor = Executors.newFixedThreadPool(2)) {
                var umNoOutro = executor.submit(desativacao(largada, a, b));
                var outroNoUm = executor.submit(desativacao(largada, b, a));
                largada.countDown();
                assertThat(List.of(umNoOutro.get(), outroNoUm.get())).containsExactlyInAnyOrder(true, false);
            }
            assertThat(cenario.<Integer>noClube(
                            a.clubeId(),
                            () -> jdbc.queryForObject(
                                    "select count(*) from usuario where ativo and perfil = 'GESTOR'", Integer.class)))
                    .isEqualTo(1);
        }
    }

    private Callable<Boolean> desativacao(CountDownLatch largada, Usuario autor, Usuario alvo) {
        return () -> {
            largada.await();
            try {
                return cenario.noClube(autor.clubeId(), () -> {
                    gestao.desativar(autor.id(), alvo.id());
                    return true;
                });
            } catch (org.springframework.security.access.AccessDeniedException e) {
                return false;
            }
        };
    }

    @Test
    void tokenDeGestorDesativadoJaNaoManda() throws Exception {
        Usuario outro = cenario.novoUsuario(gestor.clubeId(), Perfil.GESTOR);
        Usuario alvo = cenario.novoUsuario(gestor.clubeId(), Perfil.ANALISTA);
        String acessoAntigo = bearer(mvc, outro);
        agir(gestor, outro.id(), "desativar").andExpect(status().isOk());

        mvc.perform(post("/api/v1/usuarios/" + alvo.id() + "/desativar").header("Authorization", acessoAntigo))
                .andExpect(status().isForbidden());
    }

    @Test
    void gestorNaoAlcancaUsuarioDeOutroClubeNemReusaEmail() throws Exception {
        Usuario deOutro = cenario.novoUsuario(Perfil.MEDICO);

        for (String acao : List.of("desativar", "reativar", "convite")) {
            agir(gestor, deOutro.id(), acao).andExpect(status().isNotFound());
        }
        atualizar(gestor, deOutro.id(), "Invasor", Perfil.GESTOR).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/usuarios/" + deOutro.id() + "/historico").header("Authorization", bearer(mvc, gestor)))
                .andExpect(status().isNotFound());
        convidar(gestor, deOutro.email().toUpperCase(), Perfil.MEDICO).andExpect(status().isConflict());
        status().isOk().match(login(mvc, deOutro.email(), SENHA_PADRAO));
    }

    @Test
    void esqueciASenhaRespondeIgualEOLinkTrocaASenhaUmaVez(CapturedOutput log) throws Exception {
        Usuario ana = cenario.novoUsuario(gestor.clubeId(), Perfil.COMISSAO_TECNICA);
        Usuario inativo = cenario.salvar(
                cenario.novoUsuario(gestor.clubeId(), Perfil.ANALISTA).desativado());
        String inexistente = novoEmail();
        var sessao = login(mvc, ana.email(), SENHA_PADRAO);

        for (String email : List.of(ana.email(), inativo.email(), inexistente)) {
            assertThat(esqueci(email)
                            .andExpect(status().isAccepted())
                            .andReturn()
                            .getResponse()
                            .getContentAsString())
                    .isEmpty();
        }

        String token = tokenDoEmail(ana.email(), 1);
        comToken("link", token).andExpect(jsonPath("$.tipo").value("RECUPERACAO"));
        definir(token, SENHA_NOVA).andExpect(status().isNoContent());

        status().isUnauthorized().match(login(mvc, ana.email(), SENHA_PADRAO));
        status().isOk().match(login(mvc, ana.email(), SENHA_NOVA));
        mvc.perform(post("/api/v1/auth/renovar").cookie(new Cookie("gf_renovacao", cookieRenovacao(sessao))))
                .andExpect(status().isUnauthorized());
        definir(token, "outra frase comprida").andExpect(status().isGone());
        assertThat(caixa.aguardar(ana.email(), 2))
                .extracting(CaixaDeEmail.Email::assunto)
                .contains("Sua senha foi trocada");
        assertThat(caixa.para(inativo.email())).isEmpty();
        assertThat(caixa.para(inexistente)).isEmpty();
        assertThat(log.getAll()).doesNotContain(token).doesNotContain(ana.email());
    }

    @Test
    void pedidosDeRecuperacaoEmExcessoNaoMandamMaisEmail() throws Exception {
        Usuario ana = cenario.novoUsuario(gestor.clubeId(), Perfil.ANALISTA);
        for (int i = 1; i <= 3; i++) {
            esqueci(ana.email()).andExpect(status().isAccepted());
            assertThat(caixa.aguardar(ana.email(), i)).hasSize(i);
        }
        esqueci(ana.email()).andExpect(status().isAccepted());
        Thread.sleep(1000);
        assertThat(caixa.para(ana.email())).hasSize(3);
    }

    @ParameterizedTest
    @EnumSource(Perfil.class)
    void qualquerPerfilTrocaAPropriaSenha(Perfil perfil) throws Exception {
        Usuario usuario = cenario.novoUsuario(gestor.clubeId(), perfil);
        var sessao = login(mvc, usuario.email(), SENHA_PADRAO);

        trocar(usuario, "errada-errada", SENHA_NOVA)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("A senha atual não confere."));
        trocar(usuario, SENHA_PADRAO, SENHA_PADRAO).andExpect(status().isBadRequest());
        var troca = trocar(usuario, SENHA_PADRAO, SENHA_NOVA)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenAcesso").isNotEmpty())
                .andReturn();

        status().isUnauthorized().match(login(mvc, usuario.email(), SENHA_PADRAO));
        status().isOk().match(login(mvc, usuario.email(), SENHA_NOVA));
        // Antes da antiga: reapresentar uma sessão encerrada derruba todas, por suspeita de vazamento.
        mvc.perform(post("/api/v1/auth/renovar").cookie(new Cookie("gf_renovacao", cookieRenovacao(troca))))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/auth/renovar").cookie(new Cookie("gf_renovacao", cookieRenovacao(sessao))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void excessoDeSenhaErradaDevolve429EARecuperacaoLibera() throws Exception {
        Usuario ana = cenario.novoUsuario(gestor.clubeId(), Perfil.ANALISTA);
        for (int i = 0; i < 10; i++) {
            status().isUnauthorized().match(login(mvc, ana.email(), "errada"));
        }
        var bloqueado = login(mvc, ana.email(), SENHA_PADRAO);
        status().isTooManyRequests().match(bloqueado);
        assertThat(Integer.parseInt(bloqueado.getResponse().getHeader("Retry-After")))
                .isBetween(1, 900);

        esqueci(ana.email());
        definir(tokenDoEmail(ana.email(), 1), SENHA_NOVA).andExpect(status().isNoContent());
        status().isOk().match(login(mvc, ana.email(), SENHA_NOVA));
    }

    @Test
    void trilhaNaoPodeSerAlteradaPelaAplicacao() {
        for (String privilegio : List.of("UPDATE", "DELETE")) {
            assertThat(jdbc.queryForObject(
                            "select has_table_privilege(current_user, 'evento_de_usuario', ?)",
                            Boolean.class,
                            privilegio))
                    .isFalse();
        }
    }

    @Test
    void limpezaApagaSoOQueVenceuHaTempo() throws Exception {
        Usuario ana = cenario.novoUsuario(gestor.clubeId(), Perfil.ANALISTA);
        login(mvc, ana.email(), SENHA_PADRAO);
        login(mvc, ana.email(), SENHA_PADRAO);
        jdbc.update("""
                update token_renovacao set expira_em = now() - interval '30 days'
                where id = (select id from token_renovacao where usuario_id = ? limit 1)
                """, ana.id());

        limpeza.executar();

        assertThat(jdbc.queryForObject(
                        "select count(*) from token_renovacao where usuario_id = ?", Integer.class, ana.id()))
                .isEqualTo(1);
    }

    private static String novoEmail() {
        return "pessoa-" + UUID.randomUUID() + "@teste.dev";
    }

    private ResultActions convidar(Usuario autor, String email, Perfil perfil) throws Exception {
        return mvc.perform(post("/api/v1/usuarios")
                .header("Authorization", bearer(mvc, autor))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        "{\"nome\":\"Pessoa Convidada\",\"email\":\"%s\",\"perfil\":\"%s\"}".formatted(email, perfil)));
    }

    private ResultActions agir(Usuario autor, Object id, String acao) throws Exception {
        return mvc.perform(post("/api/v1/usuarios/" + id + "/" + acao).header("Authorization", bearer(mvc, autor)));
    }

    private ResultActions atualizar(Usuario autor, UUID id, String nome, Perfil perfil) throws Exception {
        return mvc.perform(put("/api/v1/usuarios/" + id)
                .header("Authorization", bearer(mvc, autor))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"%s\",\"perfil\":\"%s\"}".formatted(nome, perfil)));
    }

    private ResultActions comToken(String acao, String token) throws Exception {
        return publico(acao, "{\"token\":\"%s\"}".formatted(token));
    }

    private ResultActions definir(String token, String senha) throws Exception {
        return publico("definir", "{\"token\":\"%s\",\"senha\":\"%s\"}".formatted(token, senha));
    }

    private ResultActions esqueci(String email) throws Exception {
        return publico("esqueci", "{\"email\":\"%s\"}".formatted(email));
    }

    private ResultActions publico(String acao, String corpo) throws Exception {
        return mvc.perform(post("/api/v1/auth/senha/" + acao)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo));
    }

    private ResultActions trocar(Usuario usuario, String atual, String nova) throws Exception {
        return mvc.perform(post("/api/v1/me/senha")
                .header("Authorization", bearer(mvc, usuario))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"senhaAtual\":\"%s\",\"senhaNova\":\"%s\"}".formatted(atual, nova)));
    }

    private static String idDe(ResultActions resultado, String caminho) throws Exception {
        return JsonPath.read(resultado.andReturn().getResponse().getContentAsString(), caminho);
    }

    /** Token do link que chegou por e-mail, ignorando os já conhecidos. */
    private String tokenDoEmail(String email, int quantos, String... conhecidos) {
        for (CaixaDeEmail.Email recebido : caixa.aguardar(email, quantos)) {
            Matcher link = Pattern.compile("/definir-senha#([\\w-]+)").matcher(recebido.texto());
            if (link.find() && !List.of(conhecidos).contains(link.group(1))) {
                return link.group(1);
            }
        }
        throw new AssertionError("nenhum link novo para o destinatário");
    }
}
