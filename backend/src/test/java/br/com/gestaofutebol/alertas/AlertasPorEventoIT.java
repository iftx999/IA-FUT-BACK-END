package br.com.gestaofutebol.alertas;

import static br.com.gestaofutebol.suporte.Autenticacao.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.Placar;
import br.com.gestaofutebol.calendario.dominio.SituacaoPartida;
import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.compartilhado.aplicacao.CaixaDeSaida;
import br.com.gestaofutebol.compartilhado.aplicacao.Calendario;
import br.com.gestaofutebol.compartilhado.aplicacao.SaidaDeEventos;
import br.com.gestaofutebol.disciplina.dominio.EstadoDisciplinar;
import br.com.gestaofutebol.disciplina.dominio.SituacaoDisciplinarAlterada;
import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Posicao;
import br.com.gestaofutebol.fadiga.aplicacao.MonitorDeFadiga;
import br.com.gestaofutebol.fadiga.dominio.FadigaAlterada;
import br.com.gestaofutebol.fadiga.dominio.NivelDeFadiga;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.ingestao.aplicacao.ColetaServico;
import br.com.gestaofutebol.ingestao.dominio.ColetaBruta;
import br.com.gestaofutebol.ingestao.dominio.ConflitoDeFontes;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.ConectorProgramavel;
import br.com.gestaofutebol.suporte.FilaDeEventos;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

/** T018: alertas por evento (fila real), fadiga, falha de coleta, conflito de fontes e idempotência. */
@TesteDeIntegracao
class AlertasPorEventoIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    Cenario cenario;

    @Autowired
    FilaDeEventos fila;

    @Autowired
    MonitorDeFadiga monitor;

    @Autowired
    CaixaDeSaida caixa;

    @Autowired
    SaidaDeEventos saida;

    @Autowired
    ColetaServico coletas;

    @Autowired
    ConectorProgramavel conector;

    @Autowired
    RabbitTemplate rabbit;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    JsonMapper json;

    Clube clube;
    Usuario gestor;
    Usuario comissao;
    Usuario preparador;
    Usuario analista;
    List<Atleta> atletas;
    Competicao competicao;
    LocalDate hoje;

    @BeforeEach
    void preparar() {
        clube = cenario.novoClube();
        gestor = cenario.novoUsuario(clube.id(), Perfil.GESTOR);
        comissao = cenario.novoUsuario(clube.id(), Perfil.COMISSAO_TECNICA);
        preparador = cenario.novoUsuario(clube.id(), Perfil.PREPARACAO_FISICA);
        analista = cenario.novoUsuario(clube.id(), Perfil.ANALISTA);
        atletas = IntStream.range(0, 16)
                .mapToObj(i -> cenario.novoAtleta(clube.id(), "Atleta " + (char) ('A' + i), Posicao.MEIO_CAMPO))
                .toList();
        competicao = cenario.novaCompeticao(clube.id());
        hoje = LocalDate.now(Calendario.FUSO);
    }

    @Test
    void atletaQuePassaAFadigaAltaGeraUmAlertaComOMotivo() throws Exception {
        // Três jogos em 7 dias, 90 min cada: 270 min e 3 jogos (sugestão: alta) para os 11 titulares.
        tresJogosNaSemana();

        List<MonitorDeFadiga.Mudanca> mudancas = monitor.reavaliar(clube.id());
        assertThat(mudancas).filteredOn(m -> m.atual() == NivelDeFadiga.ALTA).hasSize(11);
        fila.aguardarAlertas(clube.id());

        for (Usuario u : new Usuario[] {preparador, comissao}) {
            notificacoes(u)
                    .andExpect(jsonPath("$.itens", hasSize(11)))
                    .andExpect(jsonPath("$.itens[*].tipo", everyItem(is("FADIGA"))))
                    .andExpect(jsonPath("$.itens[*].prioridade", everyItem(is("ATENCAO"))))
                    .andExpect(jsonPath(campo(0, "titulo")).value("Atleta A está com fadiga alta"))
                    .andExpect(jsonPath(campo(0, "mensagem"))
                            .value("270 min jogados em 7 dias (limite: 270); 3 jogos em 7 dias (limite: 3)."));
        }
        notificacoes(gestor).andExpect(jsonPath("$.itens", hasSize(0)));
        notificacoes(analista).andExpect(jsonPath("$.itens", hasSize(0)));

        // Nada mudou: a reavaliação não publica, e o atleta que continua em fadiga alta não é avisado de novo.
        assertThat(monitor.reavaliar(clube.id())).isEmpty();
        fila.aguardarAlertas(clube.id());
        notificacoes(preparador).andExpect(jsonPath("$.itens", hasSize(11)));
    }

    @Test
    void lancamentoDeMinutosReavaliaAFadigaSozinho() throws Exception {
        Partida[] jogos = tresJogosNaSemana();
        // Registrar os minutos (aqui, o mesmo que o padrão) dispara a reavaliação depois do commit.
        mvc.perform(put("/api/v1/partidas/" + jogos[0].id() + "/minutos")
                        .header("Authorization", bearer(mvc, preparador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"duracaoMin\":90,\"substituicoes\":[]}"))
                .andExpect(status().isOk());

        aguardar(
                () -> cenario.noClube(
                                clube.id(),
                                () -> jdbc.queryForObject(
                                        "SELECT count(*) FROM fadiga_atleta WHERE nivel = 'ALTA'", Long.class))
                        == 11,
                "monitor gravou os níveis");
        fila.aguardarAlertas(clube.id());
        notificacoes(preparador).andExpect(jsonPath("$.itens", hasSize(11)));
    }

    @Test
    void reprocessarOEventoNaoDuplicaOAlerta() throws Exception {
        tresJogosNaSemana();
        monitor.reavaliar(clube.id());
        fila.aguardarAlertas(clube.id());
        notificacoes(preparador).andExpect(jsonPath("$.itens", hasSize(11)));

        Map<String, Object> gravado = cenario.noClube(
                clube.id(),
                () -> jdbc.queryForMap(
                        "SELECT id, conteudo FROM evento_saida WHERE nome = ? LIMIT 1", FadigaAlterada.NOME));
        String conteudo = (String) gravado.get("conteudo");
        UUID mesmoId = (UUID) gravado.get("id");
        UUID outroId = UUID.randomUUID();
        // O broker entrega de novo (pelo menos uma vez) e uma cópia chega com outro id de mensagem.
        enviar(FadigaAlterada.NOME, mesmoId, conteudo);
        enviar(FadigaAlterada.NOME, outroId, conteudo);
        fila.aguardarProcessado(clube.id(), outroId);

        notificacoes(preparador).andExpect(jsonPath("$.itens", hasSize(11)));
        notificacoes(comissao).andExpect(jsonPath("$.itens", hasSize(11)));
    }

    @Test
    void eventoQueNaoChegouAoBrokerEPublicadoDeNovo() throws Exception {
        // Gravado na caixa de saída, mas o processo caiu antes de publicar (nenhuma entrega depois do commit).
        var evento = new SituacaoDisciplinarAlterada(
                clube.id(),
                atletas.getFirst().id(),
                competicao.id(),
                EstadoDisciplinar.REGULAR,
                EstadoDisciplinar.PENDURADO,
                0,
                UUID.randomUUID());
        cenario.noClube(clube.id(), () -> {
            saida.gravar(
                    new SaidaDeEventos.EventoGravado(
                            UUID.randomUUID(), clube.id(), evento.nomeDoEvento(), json.writeValueAsString(evento)),
                    Instant.now());
            return null;
        });
        notificacoes(comissao).andExpect(jsonPath("$.itens", hasSize(0)));

        assertThat(caixa.republicarPendentes()).isPositive();
        fila.aguardarAlertas(clube.id());
        notificacoes(comissao)
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].tipo").value("PENDURADO"))
                .andExpect(jsonPath("$.itens[0].titulo").value("Atleta A está pendurado"));
    }

    @Test
    void fonteComFalhasSeguidasGeraUmUnicoAlertaAteVoltar() throws Exception {
        UUID fonte = cadastrarFonte("Fonte quebrada");
        conector.sempreFalha(fonte);
        jogoDaqui(Duration.ofMinutes(60));
        jogoDaqui(Duration.ofMinutes(90));

        List<ColetaBruta> falhas = coletas.coletarDevidas(clube.id());
        assertThat(falhas).hasSize(2);
        falhas.forEach(f -> fila.aguardarProcessado(clube.id(), f.id()));

        notificacoes(analista)
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].tipo").value("FALHA_DE_COLETA"))
                .andExpect(jsonPath("$.itens[0].prioridade").value("ATENCAO"))
                .andExpect(jsonPath("$.itens[0].titulo").value("A coleta da fonte Fonte quebrada está falhando"))
                .andExpect(jsonPath("$.itens[0].mensagem").value(containsString("fonte fora do ar")))
                .andExpect(jsonPath("$.itens[0].atletaId").isEmpty());
        notificacoes(gestor).andExpect(jsonPath("$.itens", hasSize(0)));

        // A fonte volta; uma falha depois disso abre uma sequência nova e avisa de novo.
        conector.normal(fonte);
        jogoDaqui(Duration.ofMinutes(100));
        assertThat(coletas.coletarDevidas(clube.id())).hasSize(1);
        conector.sempreFalha(fonte);
        jogoDaqui(Duration.ofMinutes(110));
        List<ColetaBruta> nova = coletas.coletarDevidas(clube.id());
        assertThat(nova).hasSize(1);
        fila.aguardarProcessado(clube.id(), nova.getFirst().id());
        notificacoes(analista).andExpect(jsonPath("$.itens", hasSize(2)));
    }

    @Test
    void conflitoEntreFontesAvisaOAnalistaUmaVez() throws Exception {
        UUID partida = UUID.randomUUID();
        var valores = List.of(
                new ConflitoDeFontes.Valor("Fonte A", "2 x 1"), new ConflitoDeFontes.Valor("Tabela oficial", "2 x 2"));
        var primeiro = new ConflitoDeFontes(
                UUID.randomUUID(), clube.id(), partida, "Clube x Rival, 06/12", "placar", valores, Instant.now());
        // A mesma divergência detectada de novo, em outro evento.
        var repetido = new ConflitoDeFontes(
                UUID.randomUUID(), clube.id(), partida, "Clube x Rival, 06/12", "placar", valores, Instant.now());
        rabbit.convertAndSend("gf.ingestao", "coleta.conflito", primeiro);
        rabbit.convertAndSend("gf.ingestao", "coleta.conflito", repetido);
        fila.aguardarProcessado(clube.id(), primeiro.eventoId());
        fila.aguardarProcessado(clube.id(), repetido.eventoId());

        notificacoes(analista)
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].tipo").value("FONTES_EM_CONFLITO"))
                .andExpect(jsonPath("$.itens[0].titulo").value("Fontes em conflito: placar"))
                .andExpect(jsonPath("$.itens[0].mensagem")
                        .value("Clube x Rival, 06/12. Fonte A: 2 x 1; Tabela oficial: 2 x 2. Confira antes de usar"
                                + " o dado."));
        notificacoes(comissao).andExpect(jsonPath("$.itens", hasSize(0)));
    }

    private ResultActions notificacoes(Usuario u) throws Exception {
        return mvc.perform(get("/api/v1/notificacoes?tamanho=50").header("Authorization", bearer(mvc, u)));
    }

    private String campo(int atleta, String nome) {
        return "$.itens[?(@.atletaId=='%s')].%s".formatted(atletas.get(atleta).id(), nome);
    }

    private void enviar(String nome, UUID id, String conteudo) {
        rabbit.send(
                "gf.eventos",
                nome,
                MessageBuilder.withBody(conteudo.getBytes(StandardCharsets.UTF_8))
                        .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                        .setMessageId(id.toString())
                        .setHeader("__TypeId__", nome)
                        .build());
    }

    private Partida[] tresJogosNaSemana() throws Exception {
        Partida[] jogos = {jogoEncerrado(1), jogoEncerrado(3), jogoEncerrado(5)};
        for (Partida jogo : jogos) {
            escalar(jogo);
        }
        return jogos;
    }

    /** Partida encerrada às 15h (Brasília) de N dias atrás. */
    private Partida jogoEncerrado(int diasAtras) {
        Instant quando = hoje.minusDays(diasAtras)
                .atTime(LocalTime.of(15, 0))
                .atZone(Calendario.FUSO)
                .toInstant();
        Partida p = cenario.novaPartida(
                competicao,
                diasAtras + 1,
                quando,
                clube.timeId(),
                cenario.novoTime().id());
        return cenario.resultado(p, SituacaoPartida.ENCERRADA, new Placar(1, 0));
    }

    /** Titulares: atletas 0 a 10; reservas: 11 a 14. */
    private void escalar(Partida jogo) throws Exception {
        String titulares = IntStream.range(0, 11)
                .mapToObj(i -> "\"" + atletas.get(i).id() + "\"")
                .collect(Collectors.joining(","));
        String reservas = IntStream.range(11, 15)
                .mapToObj(i -> "\"" + atletas.get(i).id() + "\"")
                .collect(Collectors.joining(","));
        mvc.perform(put("/api/v1/partidas/" + jogo.id() + "/escalacao")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"formacao\":\"4-3-3\",\"titulares\":[%s],\"reservas\":[%s]}"
                                .formatted(titulares, reservas)))
                .andExpect(status().isOk());
    }

    private Partida jogoDaqui(Duration daqui) {
        Instant quando = Instant.now().plus(daqui).truncatedTo(ChronoUnit.MINUTES);
        return cenario.novaPartida(
                competicao, 1, quando, clube.timeId(), cenario.novoTime().id());
    }

    private UUID cadastrarFonte(String nome) throws Exception {
        String resposta = mvc.perform(post("/api/v1/fontes")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"%s","tipo":"OFICIAL","url":"https://fonte.teste","conector":"teste","direitoDeColetaConfirmado":true,\
                                "pesoDeConfianca":0.9,"modoDeUso":"ALIMENTA_RELATORIO","ativa":true,\
                                "antecedenciasMin":[120]}""".formatted(nome)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return UUID.fromString(JsonPath.read(resposta, "$.id"));
    }

    private static void aguardar(java.util.function.BooleanSupplier condicao, String descricao)
            throws InterruptedException {
        Instant limite = Instant.now().plus(Duration.ofSeconds(20));
        while (!condicao.getAsBoolean()) {
            if (Instant.now().isAfter(limite)) {
                throw new AssertionError("esperava: " + descricao);
            }
            Thread.sleep(50);
        }
    }
}
