package br.com.gestaofutebol.adversario;

import static br.com.gestaofutebol.suporte.Autenticacao.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.adversario.aplicacao.MonitorDaEscalacaoProvavel;
import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.ingestao.aplicacao.ColetaServico;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.ComApiFootballLocal;
import br.com.gestaofutebol.suporte.FilaDeEventos;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Escalação provável (T029) de ponta a ponta com as respostas reais da Série A 2024: a escalação que o
 * Corinthians usou na rodada 38 vira fato, aparece como provável no próximo jogo contra ele e uma notícia de
 * lesão muda os 11 e avisa a comissão uma vez.
 */
@TesteDeIntegracao
class EscalacaoProvavelIT extends ComApiFootballLocal {

    private static final Duration PRAZO = Duration.ofSeconds(30);

    @Autowired
    MockMvc mvc;

    @Autowired
    Cenario cenario;

    @Autowired
    ColetaServico coletas;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    MonitorDaEscalacaoProvavel monitor;

    @Autowired
    FilaDeEventos fila;

    @Test
    void escalacao_usada_vira_provavel_com_selo_e_a_mudanca_avisa_a_comissao_uma_vez() throws Exception {
        Clube clube = cenario.novoClube();
        Usuario gestor = cenario.novoUsuario(clube.id(), Perfil.GESTOR);
        Usuario comissao = cenario.novoUsuario(clube.id(), Perfil.COMISSAO_TECNICA);
        Usuario analista = cenario.novoUsuario(clube.id(), Perfil.ANALISTA);
        Time rival = cenario.novoTime();
        UUID competicao = cadastrarCompeticao(gestor);
        Instant inicio = Instant.now().minus(Duration.ofHours(4)).truncatedTo(ChronoUnit.MINUTES);
        UUID contraORival = lancarPartida(gestor, competicao, inicio, clube.timeId(), rival.id());
        cadastrarFonte(gestor);
        API.limpar();
        UUID coleta = coletas.coletarDevidas(clube.id()).getFirst().id();
        aguardarImportacao(clube.id(), coleta);
        ligarCompeticao(analista, competicao);
        UUID gremioCorinthians = partidaImportada(clube.id(), "1180725");
        aguardarEscalacoes(clube.id(), gremioCorinthians);

        UUID corinthians = jdbc.queryForObject("SELECT id FROM time_futebol WHERE nome = 'Corinthians'", UUID.class);
        UUID proxima = lancarPartida(
                gestor,
                competicao,
                Instant.now().plus(Duration.ofDays(3)).truncatedTo(ChronoUnit.MINUTES),
                clube.timeId(),
                corinthians);

        String antes = consultar(comissao, proxima);
        assertThat(JsonPath.<String>read(antes, "$.base")).isEqualTo("HISTORICO");
        assertThat(JsonPath.<String>read(antes, "$.adversarioNome")).isEqualTo("Corinthians");
        assertThat(JsonPath.<List<String>>read(antes, "$.titulares[*].nome"))
                .hasSize(11)
                .contains("Yuri Alberto");
        assertThat(JsonPath.<List<String>>read(antes, "$.titulares[*].selo")).containsOnly("NAO_CONFIRMADO");
        assertThat(JsonPath.<List<String>>read(antes, "$.fatos[*].tipo")).contains("ESCALACAO");
        assertThat(JsonPath.<String>read(antes, "$.ultimoJogo.partidaId")).isEqualTo(gremioCorinthians.toString());
        assertThat(JsonPath.<List<String>>read(antes, "$.ultimoJogo.sairam")).isEmpty();

        // O primeiro cálculo é o ponto de partida; sem mudança, o monitor não avisa.
        assertThat(monitor.reavaliar(clube.id())).isEmpty();
        assertThat(monitor.reavaliar(clube.id())).isEmpty();

        noticiaDeLesao(clube.id(), corinthians, "Yuri Alberto");
        assertThat(monitor.reavaliar(clube.id()))
                .hasValueSatisfying(m -> assertThat(m.sairam()).containsExactly("Yuri Alberto"));
        assertThat(monitor.reavaliar(clube.id())).isEmpty();

        String depois = consultar(comissao, proxima);
        assertThat(JsonPath.<List<String>>read(depois, "$.titulares[*].nome")).doesNotContain("Yuri Alberto");
        assertThat(JsonPath.<List<String>>read(depois, "$.fora[*].nome")).containsExactly("Yuri Alberto");
        assertThat(JsonPath.<List<String>>read(depois, "$.ultimoJogo.sairam")).containsExactly("Yuri Alberto");

        fila.aguardarAlertas(clube.id());
        String daComissao = notificacoes(comissao);
        assertThat(JsonPath.<List<String>>read(daComissao, "$.itens[?(@.tipo=='ESCALACAO')].titulo"))
                .containsExactly("Escalação provável mudou: Corinthians");
        assertThat(JsonPath.<List<String>>read(daComissao, "$.itens[?(@.tipo=='ESCALACAO')].link"))
                .containsExactly("/tatica?partida=" + proxima + "&lado=adversario");
        // O alerta diz quem saiu, nunca por quê.
        assertThat(JsonPath.<List<String>>read(daComissao, "$.itens[?(@.tipo=='ESCALACAO')].mensagem"))
                .singleElement()
                .satisfies(m -> assertThat(m).contains("Sai: Yuri Alberto").doesNotContainIgnoringCase("les"));
        assertThat(JsonPath.<List<String>>read(notificacoes(gestor), "$.itens[*].tipo"))
                .doesNotContain("ESCALACAO");

        // Adversário sem escalação nas fontes: sem dado, com o motivo.
        String semDado = consultar(comissao, contraORival);
        assertThat(JsonPath.<List<Object>>read(semDado, "$.titulares")).isEmpty();
        assertThat(JsonPath.<String>read(semDado, "$.semDado")).isNotBlank();
    }

    @Test
    void outro_clube_nao_ve_a_partida() throws Exception {
        Clube clube = cenario.novoClube();
        Usuario gestor = cenario.novoUsuario(clube.id(), Perfil.GESTOR);
        UUID partida = lancarPartida(
                gestor,
                cadastrarCompeticao(gestor),
                Instant.now().plus(Duration.ofDays(3)).truncatedTo(ChronoUnit.MINUTES),
                clube.timeId(),
                cenario.novoTime().id());
        Usuario deFora = cenario.novoUsuario(cenario.novoClube().id(), Perfil.GESTOR);
        mvc.perform(get("/api/v1/partidas/" + partida + "/escalacao-provavel")
                        .header("Authorization", bearer(mvc, deFora)))
                .andExpect(status().isNotFound());
    }

    private String consultar(Usuario u, UUID partida) throws Exception {
        return mvc.perform(get("/api/v1/partidas/" + partida + "/escalacao-provavel")
                        .header("Authorization", bearer(mvc, u)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
    }

    private String notificacoes(Usuario u) throws Exception {
        return mvc.perform(get("/api/v1/notificacoes").header("Authorization", bearer(mvc, u)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
    }

    /** Notícia de lesão como a extração a grava, publicada agora. */
    private void noticiaDeLesao(UUID clubeId, UUID time, String atleta) {
        int gravados = cenario.noClube(
                clubeId,
                () -> jdbc.update(
                        "INSERT INTO fato_verificado (id, clube_id, tipo, chave_externa, valor, descricao, confianca,"
                                + " fonte_id, coleta_id, coletado_em, times, registrado_em, atualizado_em,"
                                + " referencia_em, peso_fonte, especulado)"
                                + " SELECT gen_random_uuid(), clube_id, 'LESAO_INFORMADA', 'lesao-de-teste',"
                                + " jsonb_build_object('atleta', ?::text, 'publicadoEm', ?::text), 'notícia', 'RUMOR',"
                                + " fonte_id, coleta_id, now(), ARRAY[?::uuid], now(), now(), now(), peso_fonte, false"
                                + " FROM fato_verificado WHERE tipo = 'ESCALACAO' LIMIT 1",
                        atleta,
                        Instant.now().toString(),
                        time));
        assertThat(gravados).isEqualTo(1);
    }

    private void ligarCompeticao(Usuario analista, UUID competicao) throws Exception {
        String fila = mvc.perform(get("/api/v1/importacao/revisao").header("Authorization", bearer(mvc, analista)))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String item = JsonPath.<List<String>>read(fila, "$.itens[?(@.tipo=='COMPETICAO')].id")
                .getFirst();
        mvc.perform(put("/api/v1/importacao/revisao/" + item)
                        .header("Authorization", bearer(mvc, analista))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"entidadeId\":\"" + competicao + "\"}"))
                .andExpect(status().isOk());
    }

    private void aguardarEscalacoes(UUID clubeId, UUID partidaId) throws InterruptedException {
        Instant limite = Instant.now().plus(PRAZO);
        while (Instant.now().isBefore(limite)) {
            Long n = cenario.noClube(
                    clubeId,
                    () -> jdbc.queryForObject(
                            "SELECT count(*) FROM fato_verificado WHERE tipo = 'ESCALACAO' AND partida_id = ?",
                            Long.class,
                            partidaId));
            if (n == 2) {
                return;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("as duas escalações do jogo não viraram fato");
    }

    private void aguardarImportacao(UUID clubeId, UUID coletaId) throws InterruptedException {
        Instant limite = Instant.now().plus(PRAZO);
        while (Instant.now().isBefore(limite)) {
            Long n = cenario.noClube(
                    clubeId,
                    () -> jdbc.queryForObject(
                            "SELECT count(*) FROM importacao_coleta WHERE coleta_id = ?", Long.class, coletaId));
            if (n > 0) {
                return;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("coleta " + coletaId + " não foi importada");
    }

    private UUID partidaImportada(UUID clubeId, String idNaApi) throws InterruptedException {
        Instant limite = Instant.now().plus(PRAZO);
        while (Instant.now().isBefore(limite)) {
            List<UUID> ids = cenario.noClube(
                    clubeId,
                    () -> jdbc.queryForList(
                            "SELECT entidade_id FROM equivalencia_externa WHERE tipo = 'PARTIDA' AND id_externo = ?",
                            UUID.class,
                            idNaApi));
            if (!ids.isEmpty()) {
                return ids.getFirst();
            }
            Thread.sleep(100);
        }
        throw new AssertionError("jogo " + idNaApi + " da API-Football não foi importado");
    }

    private UUID lancarPartida(Usuario gestor, UUID competicao, Instant quando, UUID mandante, UUID visitante)
            throws Exception {
        String corpo = mvc.perform(post("/api/v1/partidas")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                "{\"competicaoId\":\"%s\",\"rodada\":38,\"dataHora\":\"%s\",\"mandanteId\":\"%s\",\"visitanteId\":\"%s\"}"
                                        .formatted(competicao, quando, mandante, visitante)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return UUID.fromString(JsonPath.read(corpo, "$.id"));
    }

    private UUID cadastrarCompeticao(Usuario gestor) throws Exception {
        String corpo = mvc.perform(post("/api/v1/competicoes")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Brasileirão Série A\",\"serie\":\"A\",\"temporada\":2024,"
                                + "\"tipo\":\"PONTOS_CORRIDOS\"}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return UUID.fromString(JsonPath.read(corpo, "$.id"));
    }

    private void cadastrarFonte(Usuario gestor) throws Exception {
        mvc.perform(post("/api/v1/fontes")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"API-Football","tipo":"API_ESPORTIVA",\
                                "url":"https://v3.football.api-sports.io/fixtures?league=71&season=2024",\
                                "conector":"api-football","direitoDeColetaConfirmado":true,"pesoDeConfianca":0.9,"modoDeUso":"ALIMENTA_RELATORIO",\
                                "ativa":true,"antecedenciasMin":[-180]}"""))
                .andExpect(status().isCreated());
    }
}
