package br.com.gestaofutebol.importacao;

import static br.com.gestaofutebol.suporte.Autenticacao.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.clube.dominio.Times;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.ingestao.aplicacao.ColetaServico;
import br.com.gestaofutebol.ingestao.dominio.ColetaBruta;
import br.com.gestaofutebol.ingestao.dominio.DadoBruto;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.ConectorProgramavel;
import br.com.gestaofutebol.suporte.EncerramentosDePartida;
import br.com.gestaofutebol.suporte.FilaDeEventos;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * T015: resultados chegam pela coleta depois do jogo, com respostas gravadas da fonte (rodada completa,
 * correção de placar, adiamento), lançamento manual marcado e conferência com a classificação oficial.
 */
@TesteDeIntegracao
class ImportacaoDePartidasIT {

    private static final Duration PRAZO = Duration.ofSeconds(20);

    @Autowired
    MockMvc mvc;

    @Autowired
    Cenario cenario;

    @Autowired
    ColetaServico coletas;

    @Autowired
    ConectorProgramavel conector;

    @Autowired
    EncerramentosDePartida encerramentos;

    @Autowired
    FilaDeEventos fila;

    @Autowired
    Times times;

    @Autowired
    JdbcTemplate jdbc;

    Clube clube;
    Usuario gestor;
    Usuario analista;
    Competicao competicao;
    Time rival;
    Time x;
    Time y;
    Instant inicio;
    Partida jogo;
    UUID fonte;
    final AtomicReference<String> resposta = new AtomicReference<>();

    @BeforeEach
    void preparar() throws Exception {
        clube = cenario.novoClube();
        gestor = cenario.novoUsuario(clube.id(), Perfil.GESTOR);
        analista = cenario.novoUsuario(clube.id(), Perfil.ANALISTA);
        competicao = cenario.novaCompeticao(clube.id());
        rival = cenario.novoTime();
        x = cenario.novoTime();
        y = cenario.novoTime();
        // O jogo do clube começou há 4 h: a coleta de 3 h depois do início está vencida.
        inicio = Instant.now().minus(Duration.ofHours(4)).truncatedTo(ChronoUnit.MINUTES);
        jogo = cenario.novaPartida(competicao, 5, inicio, clube.timeId(), rival.id());
        fonte = cadastrarFonte();
        conector.quando(
                fonte,
                c -> new DadoBruto(
                        resposta.get().getBytes(StandardCharsets.UTF_8),
                        "application/json",
                        "https://fonte.teste/rodada"));
    }

    @Test
    void rodadaCompletaEntraSozinhaECorrecaoDePlacarNaoRepeteOEncerramento() throws Exception {
        // X 3 x 0 Y e Clube 2 x 1 Rival: X 1º (saldo 3), Clube 2º, Rival 3º, Y 4º. A oficial bate.
        resposta.set(rodada("ENCERRADA", "2, 1", inicio, tabelaQueBate()));
        ColetaBruta primeira = coletarDepoisDoJogo();
        assertThat(primeira.antecedencia()).isEqualTo(Duration.ofHours(-3));
        assertThat(aguardarImportacao(primeira.id())).containsEntry("situacao", "COMPLETA");

        mvc.perform(get("/api/v1/partidas/" + jogo.id()).header("Authorization", bearer(mvc, gestor)))
                .andExpect(jsonPath("$.situacao").value("ENCERRADA"))
                .andExpect(jsonPath("$.golsMandante").value(2))
                .andExpect(jsonPath("$.golsVisitante").value(1))
                .andExpect(jsonPath("$.resultadoManual").value(false));
        UUID outroJogo = importada("jogo-2002");
        assertThat(partidasDaCompeticao()).isEqualTo(2);
        assertThat(encerramentos.vezes(jogo.id())).isEqualTo(1);
        assertThat(encerramentos.vezes(outroJogo)).isEqualTo(1);
        mvc.perform(get("/api/v1/divergencias-de-tabela").header("Authorization", bearer(mvc, analista)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(0)));

        // A fonte corrige o placar: o calendário acompanha, sem novo encerramento nem partida duplicada.
        resposta.set(rodada("ENCERRADA", "3, 1", inicio, tabelaQueBate()));
        aguardarImportacao(coletarDeNovo(primeira).id());
        mvc.perform(get("/api/v1/partidas/" + jogo.id()).header("Authorization", bearer(mvc, gestor)))
                .andExpect(jsonPath("$.golsMandante").value(3));
        assertThat(partidasDaCompeticao()).isEqualTo(2);
        assertThat(encerramentos.vezes(jogo.id())).isEqualTo(1);
        assertThat(encerramentos.vezes(outroJogo)).isEqualTo(1);
    }

    @Test
    void adiamentoNaoEncerraEANovaDataAtualizaOCalendario() throws Exception {
        resposta.set(rodada("ADIADA", null, inicio, "[]"));
        ColetaBruta primeira = coletarDepoisDoJogo();
        aguardarImportacao(primeira.id());
        mvc.perform(get("/api/v1/partidas/" + jogo.id()).header("Authorization", bearer(mvc, gestor)))
                .andExpect(jsonPath("$.situacao").value("ADIADA"))
                .andExpect(jsonPath("$.golsMandante").doesNotExist());
        assertThat(encerramentos.vezes(jogo.id())).isZero();

        // Adiada não tem coleta depois do jogo: o ciclo não coleta de novo.
        assertThat(coletas.coletarDevidas(clube.id())).isEmpty();

        Instant novaData = Instant.now().plus(Duration.ofDays(3)).truncatedTo(ChronoUnit.MINUTES);
        resposta.set(rodada("AGENDADA", null, novaData, "[]"));
        aguardarImportacao(coletarDeNovo(primeira).id());
        mvc.perform(get("/api/v1/partidas/" + jogo.id()).header("Authorization", bearer(mvc, gestor)))
                .andExpect(jsonPath("$.situacao").value("AGENDADA"))
                .andExpect(jsonPath("$.dataHora").value(novaData.toString()));
        assertThat(encerramentos.vezes(jogo.id())).isZero();
    }

    @Test
    void lancamentoManualFicaMarcadoEDivergenciaDaFonteViraConflitoSemTrocarOResultado() throws Exception {
        mvc.perform(put("/api/v1/partidas/" + jogo.id() + "/resultado")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"situacao\":\"ENCERRADA\",\"golsMandante\":1,\"golsVisitante\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultadoManual").value(true));

        resposta.set(rodada("ENCERRADA", "2, 1", inicio, "[]"));
        ColetaBruta primeira = coletarDepoisDoJogo();
        aguardarImportacao(primeira.id());

        // O lançamento continua valendo, marcado; a diferença vai para a revisão e para o alerta.
        mvc.perform(get("/api/v1/partidas/" + jogo.id()).header("Authorization", bearer(mvc, gestor)))
                .andExpect(jsonPath("$.golsMandante").value(1))
                .andExpect(jsonPath("$.resultadoManual").value(true));
        aguardar(() -> conflitosPendentes() == 1, "o conflito chegou à revisão");
        mvc.perform(get("/api/v1/conflitos").header("Authorization", bearer(mvc, analista)))
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].dado").value("resultado"))
                .andExpect(jsonPath("$.itens[0].partidaId").value(jogo.id().toString()))
                .andExpect(jsonPath("$.itens[0].valores[0].fonte").value("Lançamento manual"))
                .andExpect(jsonPath("$.itens[0].valores[0].valor").value("1 x 0"))
                .andExpect(jsonPath("$.itens[0].valores[1].fonte").value("Tabela oficial"))
                .andExpect(jsonPath("$.itens[0].valores[1].valor").value("2 x 1"));
        fila.aguardarAlertas(clube.id());
        assertThat(alertas("Fontes em conflito: resultado")).isEqualTo(1);
        assertThat(encerramentos.vezes(jogo.id())).isEqualTo(1);

        // A fonte passa a dizer o mesmo que o lançamento: o resultado vale como conferido.
        resposta.set(rodada("ENCERRADA", "1, 0", inicio, "[]"));
        aguardarImportacao(coletarDeNovo(primeira).id());
        mvc.perform(get("/api/v1/partidas/" + jogo.id()).header("Authorization", bearer(mvc, gestor)))
                .andExpect(jsonPath("$.golsMandante").value(1))
                .andExpect(jsonPath("$.resultadoManual").value(false));
        assertThat(encerramentos.vezes(jogo.id())).isEqualTo(1);
    }

    @Test
    void tabelaOficialDiferenteAlertaUmaVezEDeixaDeDivergirQuandoBate() throws Exception {
        String clubeNaFonte = nomeDoTime(clube.timeId());
        // A oficial conta um jogo do clube que a calculada não tem: 4 pontos e a liderança.
        String diferente = tabela("t-10:1:4:2", "t-30:2:3:1", "t-20:3:0:1", "t-40:4:0:1");
        resposta.set(rodada("ENCERRADA", "2, 1", inicio, diferente));
        ColetaBruta primeira = coletarDepoisDoJogo();
        aguardarImportacao(primeira.id());

        mvc.perform(get("/api/v1/divergencias-de-tabela").header("Authorization", bearer(mvc, analista)))
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].competicao").value(competicao.nome() + " " + competicao.temporada()))
                .andExpect(jsonPath("$.itens[0].fonte").value("Tabela oficial"))
                .andExpect(jsonPath("$.itens[0].diferencas", hasSize(2)))
                .andExpect(jsonPath("$.itens[0].diferencas[0].time").value(clubeNaFonte))
                .andExpect(jsonPath("$.itens[0].diferencas[0].posicaoCalculada").value(2))
                .andExpect(jsonPath("$.itens[0].diferencas[0].pontosCalculados").value(3))
                .andExpect(jsonPath("$.itens[0].diferencas[0].jogosCalculados").value(1))
                .andExpect(jsonPath("$.itens[0].diferencas[0].posicaoOficial").value(1))
                .andExpect(jsonPath("$.itens[0].diferencas[0].pontosOficiais").value(4))
                .andExpect(jsonPath("$.itens[0].diferencas[1].time").value(x.nome()));
        fila.aguardarAlertas(clube.id());
        String titulo = "Fontes em conflito: classificação de " + competicao.nome() + " " + competicao.temporada();
        assertThat(alertas(titulo)).isEqualTo(1);
        mvc.perform(get("/api/v1/notificacoes").header("Authorization", bearer(mvc, analista)))
                .andExpect(jsonPath(
                        "$.itens[0].mensagem",
                        containsString(
                                clubeNaFonte + ": 2º com 3 pts (1 j) na calculada, 1º com 4 pts (2 j) na oficial")));

        // A mesma divergência na coleta seguinte não alerta de novo.
        aguardarImportacao(coletarDeNovo(primeira).id());
        fila.aguardarAlertas(clube.id());
        assertThat(alertas(titulo)).isEqualTo(1);
        mvc.perform(get("/api/v1/divergencias-de-tabela").header("Authorization", bearer(mvc, analista)))
                .andExpect(jsonPath("$.itens", hasSize(1)));

        // A oficial passa a bater: a divergência é encerrada.
        resposta.set(rodada("ENCERRADA", "2, 1", inicio, tabelaQueBate()));
        aguardarImportacao(coletarDeNovo(primeira).id());
        mvc.perform(get("/api/v1/divergencias-de-tabela").header("Authorization", bearer(mvc, analista)))
                .andExpect(jsonPath("$.itens", hasSize(0)));
        assertThat(cenario.noClube(
                        clube.id(),
                        () -> jdbc.queryForObject(
                                "SELECT count(*) FROM divergencia_tabela WHERE situacao = 'SUPERADA'", Long.class)))
                .isEqualTo(1);
    }

    @Test
    void soAnalistaEGestorVeemAsDivergencias() throws Exception {
        Usuario comissao = cenario.novoUsuario(clube.id(), Perfil.COMISSAO_TECNICA);
        mvc.perform(get("/api/v1/divergencias-de-tabela").header("Authorization", bearer(mvc, comissao)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/divergencias-de-tabela").header("Authorization", bearer(mvc, gestor)))
                .andExpect(status().isOk());
    }

    private String tabelaQueBate() {
        return tabela("t-30:1:3:1", "t-10:2:3:1", "t-20:3:0:1", "t-40:4:0:1");
    }

    /** Linhas "idDoTime:posição:pontos:jogos" no formato padrão. */
    private String tabela(String... linhas) {
        Map<String, String> nomes =
                Map.of("t-10", nomeDoTime(clube.timeId()), "t-20", rival.nome(), "t-30", x.nome(), "t-40", y.nome());
        return Arrays.stream(linhas)
                .map(l -> l.split(":"))
                .map(l -> "{\"time\":{\"id\":\"%s\",\"nome\":\"%s\"},\"posicao\":%s,\"pontos\":%s,\"jogos\":%s}"
                        .formatted(l[0], nomes.get(l[0]), l[1], l[2], l[3]))
                .collect(Collectors.joining(",", "[", "]"));
    }

    private String rodada(String situacao, String placar, Instant dataDoJogo, String classificacao) {
        try {
            String modelo = new ClassPathResource("importacao/rodada-depois-do-jogo.json")
                    .getContentAsString(StandardCharsets.UTF_8);
            String gols = placar == null
                    ? "null"
                    : "{\"mandante\": %s, \"visitante\": %s}".formatted((Object[]) placar.split(", "));
            return modelo.replace("{{competicao}}", competicao.nome())
                    .replace("{{temporada}}", String.valueOf(competicao.temporada()))
                    .replace("{{dataDoJogo}}", dataDoJogo.toString())
                    .replace("{{inicio}}", inicio.toString())
                    .replace("{{situacao}}", situacao)
                    .replace("{{placar}}", gols)
                    .replace("{{clube}}", nomeDoTime(clube.timeId()))
                    .replace("{{rival}}", rival.nome())
                    .replace("{{x}}", x.nome())
                    .replace("{{y}}", y.nome())
                    .replace("{{classificacao}}", classificacao);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private ColetaBruta coletarDepoisDoJogo() {
        List<ColetaBruta> feitas = coletas.coletarDevidas(clube.id());
        assertThat(feitas).hasSize(1);
        return feitas.getFirst();
    }

    /** Nova coleta da mesma janela (a resposta da fonte mudou). */
    private ColetaBruta coletarDeNovo(ColetaBruta original) {
        return coletas.reexecutar(clube.id(), original.id());
    }

    private Map<String, Object> aguardarImportacao(UUID coletaId) throws InterruptedException {
        Instant limite = Instant.now().plus(PRAZO);
        while (Instant.now().isBefore(limite)) {
            List<Map<String, Object>> linhas = cenario.noClube(
                    clube.id(),
                    () -> jdbc.queryForList("SELECT * FROM importacao_coleta WHERE coleta_id = ?", coletaId));
            if (!linhas.isEmpty()) {
                return linhas.getFirst();
            }
            Thread.sleep(50);
        }
        throw new AssertionError("coleta " + coletaId + " não foi importada");
    }

    private UUID importada(String idExterno) {
        return cenario.noClube(
                clube.id(),
                () -> jdbc.queryForObject(
                        "SELECT entidade_id FROM equivalencia_externa WHERE tipo = 'PARTIDA' AND id_externo = ?",
                        UUID.class,
                        idExterno));
    }

    private long partidasDaCompeticao() {
        return cenario.noClube(
                clube.id(),
                () -> jdbc.queryForObject(
                        "SELECT count(*) FROM partida WHERE competicao_id = ?", Long.class, competicao.id()));
    }

    private long conflitosPendentes() {
        return cenario.noClube(
                clube.id(),
                () -> jdbc.queryForObject(
                        "SELECT count(*) FROM conflito_em_revisao WHERE situacao = 'PENDENTE'", Long.class));
    }

    private long alertas(String titulo) {
        return cenario.noClube(
                clube.id(),
                () -> jdbc.queryForObject(
                        "SELECT count(*) FROM notificacao WHERE usuario_id = ? AND tipo = 'FONTES_EM_CONFLITO'"
                                + " AND titulo = ?",
                        Long.class,
                        analista.id(),
                        titulo));
    }

    private String nomeDoTime(UUID id) {
        return cenario.semClube(() -> times.porId(id).orElseThrow().nome());
    }

    private UUID cadastrarFonte() throws Exception {
        String corpo = mvc.perform(post("/api/v1/fontes")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Tabela oficial","tipo":"OFICIAL","url":"https://fonte.teste","conector":"teste","direitoDeColetaConfirmado":true,\
                                "pesoDeConfianca":1,"modoDeUso":"ALIMENTA_RELATORIO","ativa":true,\
                                "antecedenciasMin":[-180]}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.antecedenciasMin[0]").value(-180))
                .andReturn()
                .getResponse()
                .getContentAsString();
        return UUID.fromString(JsonPath.read(corpo, "$.id"));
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
