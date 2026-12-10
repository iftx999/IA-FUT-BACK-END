package br.com.gestaofutebol.alertas;

import static br.com.gestaofutebol.suporte.Autenticacao.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.alertas.aplicacao.AlertaServico;
import br.com.gestaofutebol.alertas.dominio.Fato;
import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.Placar;
import br.com.gestaofutebol.calendario.dominio.SituacaoPartida;
import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.compartilhado.aplicacao.Calendario;
import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Posicao;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.suporte.CaixaDeEmail;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.FilaDeEventos;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** T010: alertas de pendurado, suspensão, lesão e retorno no painel e por e-mail. */
@TesteDeIntegracao
class AlertasIT {

    private static final String DIAGNOSTICO = "Estiramento marcado XYZ-" + UUID.randomUUID();

    @Autowired
    MockMvc mvc;

    @Autowired
    Cenario cenario;

    @Autowired
    CaixaDeEmail caixa;

    @Autowired
    AlertaServico alertas;

    @Autowired
    FilaDeEventos fila;

    Clube clube;
    Usuario gestor;
    Usuario comissao;
    Usuario medico;
    Usuario preparacao;
    Atleta joao;
    Partida[] jogos;

    @BeforeEach
    void preparar() {
        clube = cenario.novoClube();
        gestor = cenario.novoUsuario(clube.id(), Perfil.GESTOR);
        comissao = cenario.novoUsuario(clube.id(), Perfil.COMISSAO_TECNICA);
        medico = cenario.novoUsuario(clube.id(), Perfil.MEDICO);
        preparacao = cenario.novoUsuario(clube.id(), Perfil.PREPARACAO_FISICA);
        joao = cenario.novoAtleta(clube.id(), "João Pedro", Posicao.VOLANTE);
        Competicao competicao = cenario.novaCompeticao(clube.id());
        UUID adversario = cenario.novoTime().id();
        Instant base = Instant.now().minus(30, ChronoUnit.DAYS);
        jogos = new Partida[3];
        for (int i = 0; i < 3; i++) {
            jogos[i] = cenario.resultado(
                    cenario.novaPartida(
                            competicao, i + 1, base.plus(i * 7L, ChronoUnit.DAYS), clube.timeId(), adversario),
                    i < 2 ? SituacaoPartida.ENCERRADA : SituacaoPartida.EM_ANDAMENTO,
                    new Placar(0, 0));
        }
    }

    private String token(Usuario u) throws Exception {
        return bearer(mvc, u);
    }

    private void amarelo(int jogo) throws Exception {
        mvc.perform(post("/api/v1/partidas/" + jogos[jogo].id() + "/cartoes")
                        .header("Authorization", token(comissao))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"atletaId\":\"" + joao.id() + "\",\"tipo\":\"AMARELO\"}"))
                .andExpect(status().isCreated());
        // O alerta vem pela fila, depois da resposta.
        fila.aguardarAlertas(clube.id());
    }

    private ResultActions notificacoes(Usuario u) throws Exception {
        return mvc.perform(get("/api/v1/notificacoes").header("Authorization", token(u)));
    }

    private void preferencias(Usuario u, String corpo) throws Exception {
        mvc.perform(put("/api/v1/notificacoes/preferencias")
                        .header("Authorization", token(u))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isOk());
    }

    @Test
    void amareloQueDeixaPenduradoAvisaComissaoEGestor() throws Exception {
        amarelo(0);
        notificacoes(comissao).andExpect(jsonPath("$.itens", hasSize(0)));
        amarelo(1);

        for (Usuario u : new Usuario[] {comissao, gestor}) {
            notificacoes(u)
                    .andExpect(jsonPath("$.itens", hasSize(1)))
                    .andExpect(jsonPath("$.itens[0].tipo").value("PENDURADO"))
                    .andExpect(jsonPath("$.itens[0].prioridade").value("ATENCAO"))
                    .andExpect(jsonPath("$.itens[0].titulo").value("João Pedro está pendurado"))
                    .andExpect(jsonPath("$.itens[0].atletaId").value(joao.id().toString()))
                    .andExpect(jsonPath("$.itens[0].lidaEm").isEmpty());
        }
        notificacoes(medico).andExpect(jsonPath("$.itens", hasSize(0)));
        notificacoes(preparacao).andExpect(jsonPath("$.itens", hasSize(0)));

        assertThat(caixa.aguardar(comissao.email(), 1)).singleElement().satisfies(e -> {
            assertThat(e.assunto()).isEqualTo("João Pedro está pendurado");
            assertThat(e.texto()).contains("Mais um amarelo em").contains("/notificacoes");
        });
    }

    @Test
    void suspensaoCriticaIgnoraOHorarioSilencioso() throws Exception {
        LocalTime agora = LocalTime.now(Calendario.FUSO);
        preferencias(
                comissao,
                "{\"tipos\":[],\"silencioInicio\":\"%s\",\"silencioFim\":\"%s\"}"
                        .formatted(
                                agora.minusHours(1).withNano(0),
                                agora.plusHours(1).withNano(0)));
        amarelo(0);
        amarelo(1);
        amarelo(2);

        notificacoes(comissao)
                .andExpect(jsonPath("$.itens", hasSize(2)))
                .andExpect(
                        jsonPath("$.itens[?(@.tipo=='SUSPENSAO')].prioridade").value("CRITICO"))
                .andExpect(jsonPath("$.itens[?(@.tipo=='SUSPENSAO')].titulo").value("João Pedro está suspenso"));
        // Dentro do silêncio: sai só o crítico. O pendurado espera o fim da janela.
        assertThat(caixa.aguardar(comissao.email(), 1))
                .extracting(CaixaDeEmail.Email::assunto)
                .containsExactly("João Pedro está suspenso");
        // O gestor, sem silêncio, recebe os dois.
        assertThat(caixa.aguardar(gestor.email(), 2)).hasSize(2);
    }

    @Test
    void mesmoFatoNaoGeraAlertaDuplicado() throws Exception {
        Fato fato = new Fato.AtletaPendurado(clube.id(), joao.id(), joao.nome(), "Série A", UUID.randomUUID());
        cenario.noClube(clube.id(), () -> alertas.registrar(fato));
        assertThat(cenario.noClube(clube.id(), () -> alertas.registrar(fato))).isEmpty();
        notificacoes(comissao).andExpect(jsonPath("$.itens", hasSize(1)));
        notificacoes(gestor).andExpect(jsonPath("$.itens", hasSize(1)));
    }

    @Test
    void lesaoERetornoTrazemSoStatusSemDadoClinico() throws Exception {
        String tokenMedico = token(medico);
        String lesao = mvc.perform(post("/api/v1/atletas/" + joao.id() + "/lesoes")
                        .header("Authorization", tokenMedico)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"%s\",\"data\":\"%s\",\"previsaoRetorno\":\"2099-01-20\"}"
                                .formatted(DIAGNOSTICO, LocalDate.now(Calendario.FUSO))))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String lesaoId = JsonPath.read(lesao, "$.id");
        mvc.perform(put("/api/v1/lesoes/" + lesaoId + "/situacao")
                        .header("Authorization", tokenMedico)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"situacao\":\"EM_RETORNO\"}"))
                .andExpect(status().isOk());
        fila.aguardarAlertas(clube.id());

        for (Usuario u : new Usuario[] {comissao, medico}) {
            String corpo = notificacoes(u)
                    .andExpect(jsonPath("$.itens", hasSize(2)))
                    .andExpect(
                            jsonPath("$.itens[?(@.tipo=='LESAO')].prioridade").value("CRITICO"))
                    .andExpect(jsonPath("$.itens[?(@.tipo=='LESAO')].titulo").value("João Pedro está indisponível"))
                    .andExpect(
                            jsonPath("$.itens[?(@.tipo=='LESAO')].mensagem").value("Previsão de retorno: 20/01/2099."))
                    .andExpect(
                            jsonPath("$.itens[?(@.tipo=='RETORNO')].prioridade").value("INFORMATIVO"))
                    .andReturn()
                    .getResponse()
                    .getContentAsString();
            assertThat(corpo).doesNotContain(DIAGNOSTICO).doesNotContain("Estiramento");
        }
        notificacoes(gestor).andExpect(jsonPath("$.itens", hasSize(0)));
        assertThat(caixa.aguardar(comissao.email(), 2))
                .isNotEmpty()
                .allSatisfy(e -> assertThat(e.assunto() + e.texto()).doesNotContain(DIAGNOSTICO));
    }

    @Test
    void quemDesligaUmTipoDeixaDeReceber() throws Exception {
        preferencias(
                comissao, "{\"tipos\":[{\"tipo\":\"PENDURADO\",\"painel\":false,\"email\":false,\"whatsapp\":false}]}");
        mvc.perform(get("/api/v1/notificacoes/preferencias").header("Authorization", token(comissao)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipos", hasSize(8)))
                .andExpect(jsonPath("$.tipos[?(@.tipo=='FADIGA')].painel").value(true))
                .andExpect(jsonPath("$.tipos[?(@.tipo=='PENDURADO')].painel").value(false))
                .andExpect(jsonPath("$.tipos[?(@.tipo=='SUSPENSAO')].painel").value(true))
                .andExpect(jsonPath("$.emailDisponivel").value(true));
        mvc.perform(get("/api/v1/notificacoes/preferencias").header("Authorization", token(gestor)))
                .andExpect(jsonPath("$.tipos", hasSize(5)));

        amarelo(0);
        amarelo(1);
        notificacoes(comissao).andExpect(jsonPath("$.itens", hasSize(0)));
        notificacoes(gestor).andExpect(jsonPath("$.itens", hasSize(1)));
    }

    @Test
    void sinoContaNaoLidasERegistraALeitura() throws Exception {
        amarelo(0);
        amarelo(1);
        String tokenComissao = token(comissao);
        mvc.perform(get("/api/v1/notificacoes/resumo").header("Authorization", tokenComissao))
                .andExpect(jsonPath("$.naoLidas").value(1));
        String id =
                JsonPath.read(notificacoes(comissao).andReturn().getResponse().getContentAsString(), "$.itens[0].id");

        mvc.perform(post("/api/v1/notificacoes/" + id + "/leitura").header("Authorization", token(gestor)))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/notificacoes/" + id + "/leitura").header("Authorization", tokenComissao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lidaEm").isNotEmpty());
        mvc.perform(get("/api/v1/notificacoes/resumo").header("Authorization", tokenComissao))
                .andExpect(jsonPath("$.naoLidas").value(0));
        mvc.perform(get("/api/v1/notificacoes?somenteNaoLidas=true").header("Authorization", tokenComissao))
                .andExpect(jsonPath("$.itens", hasSize(0)));

        mvc.perform(post("/api/v1/notificacoes/leitura").header("Authorization", token(gestor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.naoLidas").value(0));
    }

    @Test
    void gestorDesligaUmaRegraDoClube() throws Exception {
        mvc.perform(put("/api/v1/alertas/regras/PENDURADO")
                        .header("Authorization", token(gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prioridade\":\"ATENCAO\",\"destinatarios\":[\"GESTOR\"],\"ativa\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativa").value(false));
        amarelo(0);
        amarelo(1);
        notificacoes(comissao).andExpect(jsonPath("$.itens", hasSize(0)));
        notificacoes(gestor).andExpect(jsonPath("$.itens", hasSize(0)));
        mvc.perform(get("/api/v1/alertas/regras").header("Authorization", token(gestor)))
                .andExpect(jsonPath("$.itens", hasSize(12)));
    }
}
