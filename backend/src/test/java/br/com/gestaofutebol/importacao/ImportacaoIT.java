package br.com.gestaofutebol.importacao;

import static br.com.gestaofutebol.suporte.Autenticacao.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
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
import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Posicao;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.importacao.aplicacao.ImportadorDeColeta;
import br.com.gestaofutebol.ingestao.aplicacao.ColetaServico;
import br.com.gestaofutebol.ingestao.dominio.ColetaBruta;
import br.com.gestaofutebol.ingestao.dominio.DadoBruto;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.ConectorProgramavel;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** T013: importação de uma rodada gravada (sem chamar API real), reconciliação e fila de revisão. */
@TesteDeIntegracao
class ImportacaoIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    Cenario cenario;

    @Autowired
    ColetaServico coletas;

    @Autowired
    ConectorProgramavel conector;

    @Autowired
    ImportadorDeColeta importador;

    @Autowired
    Times times;

    @Autowired
    JdbcTemplate jdbc;

    Clube clube;
    Usuario gestor;
    Usuario analista;
    Usuario comissao;
    Competicao competicao;
    Time rival;
    Time terceiro;
    Time parecido;
    Atleta joao;
    Atleta gabriel1;
    Atleta gabriel2;

    @BeforeEach
    void preparar() {
        clube = cenario.novoClube();
        gestor = cenario.novoUsuario(clube.id(), Perfil.GESTOR);
        analista = cenario.novoUsuario(clube.id(), Perfil.ANALISTA);
        comissao = cenario.novoUsuario(clube.id(), Perfil.COMISSAO_TECNICA);
        competicao = cenario.novaCompeticao(clube.id());
        rival = cenario.novoTime();
        terceiro = cenario.novoTime();
        String sufixo = UUID.randomUUID().toString().substring(0, 6);
        parecido = cenario.semClube(() -> times.salvar(
                new Time(UUID.randomUUID(), "Atlético Goianiense " + sufixo, "G" + sufixo.substring(0, 3))));
        joao = cenario.novoAtleta(clube.id(), "João Pedro", Posicao.VOLANTE);
        gabriel1 = cenario.novoAtleta(clube.id(), "Gabriel Souza", Posicao.MEIO_CAMPO);
        gabriel2 = cenario.novoAtleta(clube.id(), "Gabriel Souza", Posicao.CENTROAVANTE);
    }

    @Test
    void rodadaImportadaComNomesAmbiguosNaFilaESemDuplicarAoReimportar() throws Exception {
        Instant futuro = Instant.now().plus(5, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MINUTES);
        // Já lançada à mão: a importação reaproveita, não duplica.
        Partida manual = cenario.novaPartida(competicao, 13, futuro, rival.id(), timeDoClube());
        UUID fonte = cadastrarFonte("API de teste");
        conector.quando(
                fonte,
                c -> bruto(rodada(futuro, "Atletico-GO " + parecido.nome().substring(20))));
        ColetaBruta coleta = coletar();

        Map<String, Object> resultado = aguardarImportacao(coleta.id());
        assertThat(resultado)
                .containsEntry("situacao", "COM_PENDENCIAS")
                .containsEntry("partidas_importadas", 2)
                .containsEntry("partidas_pendentes", 1)
                .containsEntry("cartoes_importados", 1)
                .containsEntry("cartoes_pendentes", 1);
        // Jogo encerrado com placar, cartão do João (nome sem acento na fonte); o do adversário fica de fora.
        assertThat(placar("t10")).isEqualTo("ENCERRADA 2x1");
        assertThat(cartoesDoClube()).isEqualTo(1);
        assertThat(partidasDaCompeticao()).isEqualTo(3); // coleta (1h), 1001 e a manual (1003)
        assertThat(cenario.noClube(
                        clube.id(),
                        () -> jdbc.queryForObject(
                                "SELECT entidade_id FROM equivalencia_externa WHERE tipo = 'PARTIDA' AND id_externo = 'jogo-1003'",
                                UUID.class)))
                .isEqualTo(manual.id());

        // Na fila: o time abreviado e o atleta homônimo, com sugestões; nada disso foi ligado por palpite.
        String fila = mvc.perform(get("/api/v1/importacao/revisao").header("Authorization", bearer(mvc, analista)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(2)))
                .andExpect(jsonPath(
                        "$.itens[?(@.tipo=='TIME')].sugestoes[*].id",
                        hasItem(parecido.id().toString())))
                .andExpect(jsonPath(
                        "$.itens[?(@.tipo=='ATLETA')].sugestoes[*].id",
                        hasItem(gabriel2.id().toString())))
                .andExpect(jsonPath("$.itens[?(@.tipo=='ATLETA')].fonte").value("API de teste"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String time = JsonPath.<List<String>>read(fila, "$.itens[?(@.tipo=='TIME')].id")
                .getFirst();
        String atleta = JsonPath.<List<String>>read(fila, "$.itens[?(@.tipo=='ATLETA')].id")
                .getFirst();

        mvc.perform(put("/api/v1/importacao/revisao/" + time)
                        .header("Authorization", bearer(mvc, comissao))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"entidadeId\":\"" + parecido.id() + "\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/importacao/revisao/" + time)
                        .header("Authorization", bearer(mvc, analista))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"entidadeId\":\"" + joao.id() + "\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/v1/importacao/revisao/" + time)
                        .header("Authorization", bearer(mvc, analista))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"entidadeId\":\"" + parecido.id() + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("LIGADA"))
                .andExpect(jsonPath("$.pendentesRestantes").value(1));
        // A coleta foi reimportada: o jogo que esperava o nome entrou.
        assertThat(partidasDaCompeticao()).isEqualTo(4);
        assertThat(placar("t30")).isEqualTo("ENCERRADA 0x0");

        mvc.perform(put("/api/v1/importacao/revisao/" + atleta)
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"entidadeId\":\"" + gabriel2.id() + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendentesRestantes").value(0));
        assertThat(cartoesDoClube()).isEqualTo(2);
        // Quem ligou o quê fica no histórico do painel de fontes (T019).
        mvc.perform(get("/api/v1/painel-de-fontes/historico").header("Authorization", bearer(mvc, analista)))
                .andExpect(jsonPath("$.itens", hasSize(2)))
                .andExpect(jsonPath("$.itens[0].tipo").value("LIGAR_NOME"))
                .andExpect(jsonPath("$.itens[0].usuario").value(gestor.nome()))
                .andExpect(jsonPath("$.itens[0].descricao").value("Ligou \"Gabriel Souza\" a Gabriel Souza"))
                .andExpect(jsonPath("$.itens[1].usuario").value(analista.nome()));
        mvc.perform(get("/api/v1/importacao/coletas").header("Authorization", bearer(mvc, analista)))
                .andExpect(jsonPath("$.itens[0].situacao").value("COMPLETA"))
                .andExpect(jsonPath("$.itens[0].partidasImportadas").value(3))
                .andExpect(jsonPath("$.itens[0].cartoesImportados").value(1));

        // Reimportar a mesma rodada não duplica partidas nem cartões.
        cenario.noClube(clube.id(), () -> importador.importar(clube.id(), coleta.id(), fonte));
        cenario.noClube(clube.id(), () -> importador.importar(clube.id(), coleta.id(), fonte));
        assertThat(partidasDaCompeticao()).isEqualTo(4);
        assertThat(cartoesDoClube()).isEqualTo(2);
        mvc.perform(post("/api/v1/importacao/revisao/" + atleta + "/ignorar")
                        .header("Authorization", bearer(mvc, analista)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void conteudoForaDoFormatoNaoGravaNada() throws Exception {
        UUID fonte = cadastrarFonte("Fonte estranha");
        // Sem competição e com uma partida sem placar: tudo ou nada.
        conector.quando(fonte, c -> bruto("{\"partidas\":[{\"id\":\"x\"}]}"));
        UUID outra = cadastrarFonte("Fonte sem competição");
        conector.quando(outra, c -> bruto("{\"partidas\":[]}"));
        List<ColetaBruta> feitas = coletar(2);
        ColetaBruta coleta = feitas.stream()
                .filter(c -> c.fonteId().equals(fonte))
                .findFirst()
                .orElseThrow();
        ColetaBruta daOutra = feitas.stream()
                .filter(c -> c.fonteId().equals(outra))
                .findFirst()
                .orElseThrow();
        Map<String, Object> resultado = aguardarImportacao(coleta.id());
        assertThat(resultado).containsEntry("situacao", "INVALIDA").containsEntry("partidas_importadas", 0);
        assertThat((String) resultado.get("erro")).isEqualTo("campo ausente ou inválido: partidas[0].rodada");
        assertThat((String) aguardarImportacao(daOutra.id()).get("erro")).contains("competição ausente");
        assertThat(partidasDaCompeticao()).isEqualTo(1);
        mvc.perform(get("/api/v1/importacao/revisao").header("Authorization", bearer(mvc, analista)))
                .andExpect(jsonPath("$.itens", hasSize(0)));
        mvc.perform(get("/api/v1/importacao/coletas").header("Authorization", bearer(mvc, gestor)))
                .andExpect(jsonPath("$.itens[*].erro", hasItem(containsString("competição ausente"))));
    }

    @Test
    void filaDeUmClubeNaoApareceParaOutro() throws Exception {
        UUID fonte = cadastrarFonte("API de teste");
        conector.quando(fonte, c -> bruto(rodada(Instant.now().plus(5, ChronoUnit.DAYS), "Desconhecido FC")));
        aguardarImportacao(coletar().id());
        String fila = mvc.perform(get("/api/v1/importacao/revisao").header("Authorization", bearer(mvc, analista)))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String id = JsonPath.<String>read(fila, "$.itens[0].id");

        Clube outro = cenario.novoClube();
        Usuario analistaDoOutro = cenario.novoUsuario(outro.id(), Perfil.ANALISTA);
        mvc.perform(get("/api/v1/importacao/revisao").header("Authorization", bearer(mvc, analistaDoOutro)))
                .andExpect(jsonPath("$.itens", hasSize(0)));
        mvc.perform(get("/api/v1/importacao/coletas").header("Authorization", bearer(mvc, analistaDoOutro)))
                .andExpect(jsonPath("$.itens", hasSize(0)));
        mvc.perform(post("/api/v1/importacao/revisao/" + id + "/ignorar")
                        .header("Authorization", bearer(mvc, analistaDoOutro)))
                .andExpect(status().isNotFound());
        // O atleta do outro clube não serve de ligação para o nome deste.
        Atleta deFora = cenario.novoAtleta(outro.id(), "Gabriel Souza", Posicao.VOLANTE);
        String atleta = JsonPath.<List<String>>read(fila, "$.itens[?(@.tipo=='ATLETA')].id")
                .getFirst();
        mvc.perform(put("/api/v1/importacao/revisao/" + atleta)
                        .header("Authorization", bearer(mvc, analista))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"entidadeId\":\"" + deFora.id() + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void opcoesParaOAnalistaEscolher() throws Exception {
        mvc.perform(get("/api/v1/importacao/opcoes?tipo=ATLETA&busca=gabriel")
                        .header("Authorization", bearer(mvc, analista)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get("/api/v1/importacao/opcoes?tipo=COMPETICAO").header("Authorization", bearer(mvc, analista)))
                .andExpect(jsonPath("$[0].nome").value(competicao.nome() + " " + competicao.temporada()));
        mvc.perform(get("/api/v1/importacao/opcoes?tipo=PARTIDA").header("Authorization", bearer(mvc, analista)))
                .andExpect(status().isBadRequest());
    }

    private UUID timeDoClube() {
        return clube.timeId();
    }

    private String rodada(Instant futuro, String nomeParecido) {
        try {
            String modelo = new ClassPathResource("importacao/rodada.json").getContentAsString(StandardCharsets.UTF_8);
            return modelo.replace("{{competicao}}", competicao.nome())
                    .replace("{{temporada}}", String.valueOf(competicao.temporada()))
                    .replace(
                            "{{passado}}",
                            Instant.now()
                                    .minus(3, ChronoUnit.DAYS)
                                    .truncatedTo(ChronoUnit.MINUTES)
                                    .toString())
                    .replace("{{futuro}}", futuro.toString())
                    .replace("{{clube}}", nomeDoTime(timeDoClube()))
                    .replace("{{rival}}", rival.nome())
                    .replace("{{terceiro}}", terceiro.nome())
                    .replace("{{parecido}}", nomeParecido);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private String nomeDoTime(UUID id) {
        return cenario.semClube(() -> times.porId(id).orElseThrow().nome());
    }

    private static DadoBruto bruto(String json) {
        return new DadoBruto(json.getBytes(StandardCharsets.UTF_8), "application/json", "https://fonte.teste/rodada");
    }

    private ColetaBruta coletar() {
        return coletar(1).getFirst();
    }

    private List<ColetaBruta> coletar(int fontes) {
        // A partida do clube daqui a 1 h abre a janela de coleta (120 min antes).
        cenario.novaPartida(
                competicao,
                12,
                Instant.now().plus(Duration.ofHours(1)).truncatedTo(ChronoUnit.MINUTES),
                timeDoClube(),
                cenario.novoTime().id());
        List<ColetaBruta> feitas = coletas.coletarDevidas(clube.id());
        assertThat(feitas).hasSize(fontes);
        return feitas;
    }

    private Map<String, Object> aguardarImportacao(UUID coletaId) throws InterruptedException {
        Instant limite = Instant.now().plusSeconds(20);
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

    private long partidasDaCompeticao() {
        return cenario.noClube(
                clube.id(),
                () -> jdbc.queryForObject(
                        "SELECT count(*) FROM partida WHERE competicao_id = ?", Long.class, competicao.id()));
    }

    private long cartoesDoClube() {
        return cenario.noClube(clube.id(), () -> jdbc.queryForObject("SELECT count(*) FROM cartao", Long.class));
    }

    /** Situação e placar da partida importada cujo mandante tem o id externo informado ("t10" = t-10). */
    private String placar(String mandanteExterno) {
        String idExterno = "t10".equals(mandanteExterno) ? "jogo-1001" : "jogo-1002";
        return cenario.noClube(
                clube.id(),
                () -> jdbc.queryForObject(
                        "SELECT p.situacao || ' ' || p.gols_mandante || 'x' || p.gols_visitante FROM partida p JOIN"
                                + " equivalencia_externa e ON e.entidade_id = p.id WHERE e.tipo = 'PARTIDA' AND"
                                + " e.id_externo = ?",
                        String.class,
                        idExterno));
    }

    private UUID cadastrarFonte(String nome) throws Exception {
        String resposta = mvc.perform(post("/api/v1/fontes")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"%s","tipo":"API_ESPORTIVA","url":"https://fonte.teste","conector":"teste","direitoDeColetaConfirmado":true,\
                                "pesoDeConfianca":0.9,"modoDeUso":"ALIMENTA_RELATORIO","ativa":true,\
                                "antecedenciasMin":[120]}""".formatted(nome)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return UUID.fromString(JsonPath.read(resposta, "$.id"));
    }
}
