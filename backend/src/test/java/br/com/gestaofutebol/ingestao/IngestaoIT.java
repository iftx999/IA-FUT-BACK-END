package br.com.gestaofutebol.ingestao;

import static br.com.gestaofutebol.suporte.Autenticacao.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.ingestao.aplicacao.ColetaServico;
import br.com.gestaofutebol.ingestao.aplicacao.DistribuidorDeColetas;
import br.com.gestaofutebol.ingestao.dominio.ColetaBruta;
import br.com.gestaofutebol.ingestao.dominio.ColetaConcluida;
import br.com.gestaofutebol.ingestao.dominio.ColetaFalhou;
import br.com.gestaofutebol.ingestao.dominio.ColetasBrutas;
import br.com.gestaofutebol.ingestao.dominio.EventoDeColeta;
import br.com.gestaofutebol.ingestao.dominio.StatusDaColeta;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.ConectorProgramavel;
import br.com.gestaofutebol.suporte.ProcessadorDeTeste;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Ingestão de ponta a ponta com PostgreSQL e RabbitMQ reais e o conector falso dos testes. */
@br.com.gestaofutebol.suporte.TesteDeIntegracao
class IngestaoIT {

    private static final Duration PRAZO = Duration.ofSeconds(15);

    @Autowired
    MockMvc mvc;

    @Autowired
    Cenario cenario;

    @Autowired
    ColetaServico coletas;

    @Autowired
    ColetasBrutas coletasBrutas;

    @Autowired
    DistribuidorDeColetas distribuidor;

    @Autowired
    ConectorProgramavel conector;

    @Autowired
    ProcessadorDeTeste processador;

    @Autowired
    RabbitTemplate rabbit;

    @Autowired
    MessageConverter conversor;

    @Autowired
    org.springframework.jdbc.core.JdbcTemplate jdbc;

    private Clube clube;
    private Usuario gestor;
    private Competicao competicao;

    @BeforeEach
    void clubeComGestor() {
        clube = cenario.novoClube();
        gestor = cenario.novoUsuario(clube.id(), Perfil.GESTOR);
        competicao = cenario.novaCompeticao(clube.id());
    }

    @Test
    void conectorFalsoAgendadoColetaGravaOBrutoEPublicaOEvento() throws Exception {
        Partida jogo = jogoDaqui(Duration.ofHours(20));
        UUID fonte = cadastrarFonte("CBF", "[2880, 1440, 120]");

        coletas.executarCiclo();

        ColetaBruta coleta = unicaColeta(fonte);
        assertThat(coleta.status()).isEqualTo(StatusDaColeta.CONCLUIDA);
        assertThat(coleta.partidaId()).isEqualTo(jogo.id());
        // Faltam 20 h: a janela devida é a de 24 h.
        assertThat(coleta.antecedencia()).isEqualTo(Duration.ofHours(24));
        assertThat(coleta.tentativas()).isEqualTo(1);
        assertThat(coleta.hashDoConteudo()).hasSize(64);
        byte[] bruto = cenario.noClube(clube.id(), () -> coletasBrutas.conteudo(clube.id(), coleta.id()))
                .orElseThrow();
        assertThat(new String(bruto, StandardCharsets.UTF_8)).contains("\"adversario\"");

        aguardar(() -> processador.vezes(coleta.id()) == 1, "o processador recebeu ColetaConcluida");

        mvc.perform(get("/api/v1/coletas")
                        .param("fonteId", fonte.toString())
                        .header("Authorization", bearer(mvc, gestor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].status").value("CONCLUIDA"))
                .andExpect(jsonPath("$.itens[0].antecedenciaMin").value(1440))
                .andExpect(jsonPath("$.itens[0].urlDeOrigem").value("https://fonte.teste/jogo"));

        // Um novo ciclo não repete a janela já coletada.
        coletas.executarCiclo();
        assertThat(conector.chamadas(fonte)).isEqualTo(1);
    }

    @Test
    void falhaRepetidaVaiParaAFilaDeFalhasSemDerrubarAsOutrasFontes() throws Exception {
        jogoDaqui(Duration.ofHours(1));
        UUID quebrada = cadastrarFonte("Fonte quebrada", "[120]");
        UUID boa = cadastrarFonte("Fonte boa", "[120]");
        conector.sempreFalha(quebrada);

        List<ColetaBruta> feitas = coletas.coletarDevidas(clube.id());

        assertThat(feitas).hasSize(2);
        ColetaBruta falha = unicaColeta(quebrada);
        assertThat(falha.status()).isEqualTo(StatusDaColeta.FALHOU);
        assertThat(falha.tentativas()).isEqualTo(3);
        assertThat(falha.erro()).contains("fonte fora do ar");
        assertThat(conector.chamadas(quebrada)).isEqualTo(3);
        assertThat(unicaColeta(boa).status()).isEqualTo(StatusDaColeta.CONCLUIDA);

        // A fila de falhas é lida pelos alertas (T018): o evento da coleta chegou e foi consumido.
        ColetaFalhou evento = (ColetaFalhou) EventoDeColeta.de(falha);
        assertThat(evento.fonteId()).isEqualTo(quebrada);
        assertThat(evento.tentativas()).isEqualTo(3);
        aguardar(
                () -> Boolean.TRUE.equals(cenario.noClube(
                        clube.id(),
                        () -> jdbc.queryForObject(
                                "SELECT EXISTS (SELECT 1 FROM evento_processado WHERE consumidor = 'alertas' AND"
                                        + " evento_id = ?)",
                                Boolean.class,
                                falha.id()))),
                "falha consumida pelos alertas");
    }

    @Test
    void reprocessarOMesmoEventoNaoDuplica() throws Exception {
        jogoDaqui(Duration.ofHours(1));
        UUID fonte = cadastrarFonte("Fonte única", "[120]");
        coletas.coletarDevidas(clube.id());
        ColetaBruta coleta = unicaColeta(fonte);
        aguardar(() -> processador.vezes(coleta.id()) == 1, "primeira entrega");

        // O broker entrega de novo (pelo menos uma vez) e a ingestão republica o mesmo evento.
        EventoDeColeta evento = EventoDeColeta.de(coleta);
        rabbit.convertAndSend("gf.ingestao", "coleta.concluida", evento);
        rabbit.convertAndSend("gf.ingestao", "coleta.concluida", evento);
        assertThat(distribuidor.distribuir((ColetaConcluida) evento)).isZero();

        Thread.sleep(500);
        assertThat(processador.vezes(coleta.id())).isEqualTo(1);
    }

    @Test
    void consumidorQueFalhaSempreMandaAMensagemParaAFilaDeMortas() throws Exception {
        jogoDaqui(Duration.ofHours(1));
        UUID fonte = cadastrarFonte("Fonte do processador quebrado", "[120]");
        processador.quebrarPara(fonte);

        coletas.coletarDevidas(clube.id());

        ColetaBruta coleta = unicaColeta(fonte);
        ColetaConcluida morta = receberNaFila("gf.ingestao.coletas.dlq", ColetaConcluida.class, coleta.id());
        assertThat(morta.fonteId()).isEqualTo(fonte);
        assertThat(processador.vezes(coleta.id())).isZero();
    }

    @Test
    void alterarOHorarioDeColetaNaoExigeCodigo() throws Exception {
        jogoDaqui(Duration.ofHours(30));
        UUID fonte = cadastrarFonte("Fonte ajustável", "[1440]");

        assertThat(coletas.coletarDevidas(clube.id())).isEmpty();

        mvc.perform(put("/api/v1/fontes/" + fonte)
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoDaFonte("Fonte ajustável", "[2160, 1440]")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.antecedenciasMin[0]").value(2160));

        List<ColetaBruta> feitas = coletas.coletarDevidas(clube.id());
        assertThat(feitas).singleElement().satisfies(c -> {
            assertThat(c.antecedencia()).isEqualTo(Duration.ofHours(36));
            assertThat(c.status()).isEqualTo(StatusDaColeta.CONCLUIDA);
        });
    }

    @Test
    void fonteInativaNaoColeta() throws Exception {
        jogoDaqui(Duration.ofHours(1));
        String corpo = corpoDaFonte("Fonte desligada", "[120]").replace("\"ativa\":true", "\"ativa\":false");
        String id = JsonPath.read(
                mvc.perform(post("/api/v1/fontes")
                                .header("Authorization", bearer(mvc, gestor))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(corpo))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.id");

        assertThat(coletas.coletarDevidas(clube.id())).isEmpty();
        assertThat(conector.chamadas(UUID.fromString(id))).isZero();
    }

    @Test
    void validaAFonte() throws Exception {
        mvc.perform(post("/api/v1/fontes")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoDaFonte("Fonte sem conector", "[120]").replace("\"teste\"", "\"inexistente\"")))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/fontes")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoDaFonte("Fonte repetida", "[120, 120]")))
                .andExpect(status().isBadRequest());
        cadastrarFonte("Fonte com nome", "[120]");
        mvc.perform(post("/api/v1/fontes")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoDaFonte("fonte com NOME", "[60]")))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/v1/fontes/conectores").header("Authorization", bearer(mvc, gestor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$")
                        .value(org.hamcrest.Matchers.contains("api-football", "rss", ConectorProgramavel.CODIGO)));
    }

    @Test
    void fontesEColetasSaoIsoladasPorClube() throws Exception {
        jogoDaqui(Duration.ofHours(1));
        UUID fonte = cadastrarFonte("Fonte do clube", "[120]");
        coletas.coletarDevidas(clube.id());
        Usuario deOutroClube = cenario.novoUsuario(Perfil.GESTOR);

        mvc.perform(get("/api/v1/fontes").header("Authorization", bearer(mvc, deOutroClube)))
                .andExpect(jsonPath("$.itens", hasSize(0)));
        mvc.perform(get("/api/v1/coletas").header("Authorization", bearer(mvc, deOutroClube)))
                .andExpect(jsonPath("$.itens", hasSize(0)));
        mvc.perform(put("/api/v1/fontes/" + fonte)
                        .header("Authorization", bearer(mvc, deOutroClube))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoDaFonte("Invasão", "[60]")))
                .andExpect(status().isNotFound());
    }

    private Partida jogoDaqui(Duration daqui) {
        Instant quando = Instant.now().plus(daqui).truncatedTo(ChronoUnit.MINUTES);
        return cenario.novaPartida(
                competicao, 1, quando, clube.timeId(), cenario.novoTime().id());
    }

    private UUID cadastrarFonte(String nome, String antecedencias) throws Exception {
        String resposta = mvc.perform(post("/api/v1/fontes")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoDaFonte(nome, antecedencias)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return UUID.fromString(JsonPath.read(resposta, "$.id"));
    }

    private static String corpoDaFonte(String nome, String antecedencias) {
        return """
                {"nome":"%s","tipo":"OFICIAL","url":"https://fonte.teste","conector":"teste","direitoDeColetaConfirmado":true,\
                "pesoDeConfianca":0.9,"modoDeUso":"ALIMENTA_RELATORIO","ativa":true,"antecedenciasMin":%s}""".formatted(nome, antecedencias);
    }

    private ColetaBruta unicaColeta(UUID fonte) {
        var pagina = cenario.noClube(
                clube.id(),
                () -> coletasBrutas.listar(
                        clube.id(), fonte, new br.com.gestaofutebol.compartilhado.dominio.PedidoPagina(0, 10)));
        assertThat(pagina.itens()).hasSize(1);
        return pagina.itens().getFirst();
    }

    /** Lê a fila até achar o evento da coleta (outras classes de teste podem ter deixado mensagens). */
    private <T extends EventoDeColeta> T receberNaFila(String fila, Class<T> tipo, UUID coletaId) {
        Instant limite = Instant.now().plus(PRAZO);
        while (Instant.now().isBefore(limite)) {
            Message mensagem = rabbit.receive(fila, 500);
            if (mensagem == null) {
                continue;
            }
            Object evento = conversor.fromMessage(mensagem);
            if (tipo.isInstance(evento) && tipo.cast(evento).coletaId().equals(coletaId)) {
                return tipo.cast(evento);
            }
        }
        throw new AssertionError("evento da coleta " + coletaId + " não chegou em " + fila);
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
