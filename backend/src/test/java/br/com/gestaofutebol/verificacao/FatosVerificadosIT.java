package br.com.gestaofutebol.verificacao;

import static br.com.gestaofutebol.suporte.Autenticacao.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.clube.dominio.Times;
import br.com.gestaofutebol.compartilhado.aplicacao.Calendario;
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
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** T014: cada resultado e cartão importado vira um fato com fonte, URL, data e confiança. */
@TesteDeIntegracao
class FatosVerificadosIT {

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
        cenario.novoAtleta(clube.id(), "João Pedro", Posicao.VOLANTE);
        cenario.novoAtleta(clube.id(), "Gabriel Souza", Posicao.MEIO_CAMPO);
        cenario.novoAtleta(clube.id(), "Gabriel Souza", Posicao.CENTROAVANTE);
    }

    @Test
    void resultadosECartoesImportadosViramFatosRastreaveis() throws Exception {
        UUID fonte = cadastrarFonte("API de teste", "API_ESPORTIVA");
        conector.quando(
                fonte, c -> bruto(rodada("Atletico-GO " + parecido.nome().substring(20))));
        ColetaBruta coleta = coletar();
        aguardarImportacao(coleta.id());

        // Jogo 1001 (com placar) e seus 3 cartões, inclusive o do adversário e o do atleta homônimo
        // ainda em revisão; o 1002 espera o nome do time e o 1003 não tem resultado.
        String lista = mvc.perform(get("/api/v1/fatos").header("Authorization", bearer(mvc, analista)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItens").value(4))
                .andExpect(jsonPath("$.itens[*].confianca", everyItem(is("RUMOR"))))
                .andExpect(jsonPath("$.itens[*].fonte.nome", everyItem(is("API de teste"))))
                .andExpect(jsonPath("$.itens[*].url", everyItem(is("https://fonte.teste/rodada"))))
                .andExpect(
                        jsonPath("$.itens[*].coletaId", everyItem(is(coleta.id().toString()))))
                .andExpect(jsonPath("$.itens[?(@.tipo=='RESULTADO')].descricao")
                        .value(nomeDoTime(clube.timeId()) + " EC 2 x 1 " + rival.nome()))
                .andExpect(jsonPath("$.itens[?(@.tipo=='RESULTADO')].valor.golsMandante")
                        .value("2"))
                .andExpect(
                        jsonPath("$.itens[?(@.tipo=='CARTAO')].chaveExterna", containsInAnyOrder("c-1", "c-2", "c-3")))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(lista).doesNotContain("SEGREDO");

        // Filtros: tipo, time, confiança e período da coleta.
        mvc.perform(get("/api/v1/fatos?tipo=CARTAO").header("Authorization", bearer(mvc, gestor)))
                .andExpect(jsonPath("$.totalItens").value(3));
        mvc.perform(get("/api/v1/fatos?timeId=" + rival.id()).header("Authorization", bearer(mvc, analista)))
                .andExpect(jsonPath("$.itens[*].chaveExterna", containsInAnyOrder("jogo-1001", "c-3")));
        mvc.perform(get("/api/v1/fatos?confianca=OFICIAL").header("Authorization", bearer(mvc, analista)))
                .andExpect(jsonPath("$.totalItens").value(0));
        LocalDate hoje = LocalDate.now(Calendario.FUSO);
        mvc.perform(get("/api/v1/fatos?de=" + hoje + "&ate=" + hoje).header("Authorization", bearer(mvc, analista)))
                .andExpect(jsonPath("$.totalItens").value(4));
        mvc.perform(get("/api/v1/fatos?de=" + hoje.plusDays(1)).header("Authorization", bearer(mvc, analista)))
                .andExpect(jsonPath("$.totalItens").value(0));
        mvc.perform(get("/api/v1/fatos?de=" + hoje + "&ate=" + hoje.minusDays(1))
                        .header("Authorization", bearer(mvc, analista)))
                .andExpect(status().isBadRequest());

        // Do fato à coleta que o originou.
        String resultado = JsonPath.<List<String>>read(lista, "$.itens[?(@.tipo=='RESULTADO')].id")
                .getFirst();
        mvc.perform(get("/api/v1/fatos/" + resultado).header("Authorization", bearer(mvc, analista)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fato.tipo").value("RESULTADO"))
                .andExpect(jsonPath("$.coletas", hasSize(1)))
                .andExpect(jsonPath("$.coletas[0].id").value(coleta.id().toString()))
                .andExpect(jsonPath("$.coletas[0].hashDoConteudo").value(coleta.hashDoConteudo()))
                .andExpect(jsonPath("$.coletas[0].url").value("https://fonte.teste/rodada"));
        mvc.perform(get("/api/v1/fatos/" + resultado).header("Authorization", bearer(mvc, comissao)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/fatos").header("Authorization", bearer(mvc, comissao)))
                .andExpect(status().isForbidden());

        // Selo de origem para quem vê a partida e o cartão, sem URL nem coleta.
        UUID partida = importado("PARTIDA", "jogo-1001");
        UUID cartao = importado("CARTAO", "c-1");
        mvc.perform(get("/api/v1/fatos/origens?item=" + partida + "&item=" + cartao)
                        .header("Authorization", bearer(mvc, comissao)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[?(@.tipo=='RESULTADO')].entidadeId").value(partida.toString()))
                .andExpect(jsonPath("$[?(@.tipo=='CARTAO')].entidadeId").value(cartao.toString()))
                .andExpect(jsonPath("$[0].fonte").value("API de teste"))
                .andExpect(jsonPath("$[0].confianca").value("RUMOR"))
                .andExpect(jsonPath("$[0]", not(hasKey("url"))));

        // Reimportar não duplica; resolver o nome pendente traz o resultado do jogo que esperava.
        cenario.noClube(clube.id(), () -> importador.importar(clube.id(), coleta.id(), fonte));
        assertThat(fatos()).isEqualTo(4);
        String fila = mvc.perform(get("/api/v1/importacao/revisao").header("Authorization", bearer(mvc, analista)))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String time = JsonPath.<List<String>>read(fila, "$.itens[?(@.tipo=='TIME')].id")
                .getFirst();
        mvc.perform(put("/api/v1/importacao/revisao/" + time)
                        .header("Authorization", bearer(mvc, analista))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"entidadeId\":\"" + parecido.id() + "\"}"))
                .andExpect(status().isOk());
        assertThat(fatos()).isEqualTo(5);
        mvc.perform(get("/api/v1/fatos?timeId=" + parecido.id()).header("Authorization", bearer(mvc, analista)))
                .andExpect(jsonPath("$.itens[0].times[1].nome").value(parecido.nome()));
        // O cartão do homônimo, ligado agora, ganha a entidade no fato.
        String atleta = JsonPath.<List<String>>read(fila, "$.itens[?(@.tipo=='ATLETA')].id")
                .getFirst();
        UUID gabriel = cenario.noClube(
                clube.id(),
                () -> jdbc.queryForObject(
                        "SELECT id FROM atleta WHERE nome = 'Gabriel Souza' AND posicao = 'CENTROAVANTE'", UUID.class));
        mvc.perform(put("/api/v1/importacao/revisao/" + atleta)
                        .header("Authorization", bearer(mvc, analista))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"entidadeId\":\"" + gabriel + "\"}"))
                .andExpect(status().isOk());
        assertThat(cenario.noClube(
                        clube.id(),
                        () -> jdbc.queryForObject(
                                "SELECT entidade_id FROM fato_verificado WHERE chave_externa = 'c-2'", UUID.class)))
                .isEqualTo(importado("CARTAO", "c-2"));
        // A coleta liga-se aos fatos que dela saíram.
        assertThat(cenario.noClube(
                        clube.id(),
                        () -> jdbc.queryForObject(
                                "SELECT count(*) FROM fato_coleta WHERE coleta_id = ?", Long.class, coleta.id())))
                .isEqualTo(5);
    }

    @Test
    void fonteOficialProduzFatoOficialENaoOficialNunca() throws Exception {
        UUID oficial = cadastrarFonte("Federação", "OFICIAL");
        conector.quando(
                oficial, c -> bruto(rodada("Atletico-GO " + parecido.nome().substring(20))));
        aguardarImportacao(coletar().id());
        mvc.perform(get("/api/v1/fatos").header("Authorization", bearer(mvc, analista)))
                .andExpect(jsonPath("$.totalItens").value(4))
                .andExpect(jsonPath("$.itens[*].confianca", everyItem(is("OFICIAL"))))
                .andExpect(jsonPath("$.itens[*].fonte.tipo", everyItem(is("OFICIAL"))));

        // A mesma rodada vinda da imprensa entra como rumor, em fatos separados.
        UUID imprensa = cadastrarFonte("Jornal", "IMPRENSA");
        conector.quando(
                imprensa, c -> bruto(rodada("Atletico-GO " + parecido.nome().substring(20))));
        conector.quando(
                oficial, c -> bruto(rodada("Atletico-GO " + parecido.nome().substring(20))));
        // A fonte nova também coleta a partida da primeira janela: espera todas as coletas.
        List<ColetaBruta> feitas = coletarTodas();
        assertThat(feitas).extracting(ColetaBruta::fonteId).contains(imprensa, oficial);
        for (ColetaBruta c : feitas) {
            aguardarImportacao(c.id());
        }
        mvc.perform(get("/api/v1/fatos?confianca=RUMOR").header("Authorization", bearer(mvc, analista)))
                .andExpect(jsonPath("$.totalItens").value(4))
                .andExpect(jsonPath("$.itens[*].fonte.nome", everyItem(is("Jornal"))));
        mvc.perform(get("/api/v1/fatos?confianca=OFICIAL").header("Authorization", bearer(mvc, analista)))
                .andExpect(jsonPath("$.totalItens").value(4))
                .andExpect(jsonPath("$.itens[*].fonte.nome", everyItem(is("Federação"))));
    }

    @Test
    void fatosDeUmClubeNaoAparecemParaOutro() throws Exception {
        UUID fonte = cadastrarFonte("API de teste", "API_ESPORTIVA");
        conector.quando(fonte, c -> bruto(rodada("Desconhecido FC")));
        aguardarImportacao(coletar().id());
        String lista = mvc.perform(get("/api/v1/fatos").header("Authorization", bearer(mvc, analista)))
                .andExpect(jsonPath("$.totalItens").value(4))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String id = JsonPath.read(lista, "$.itens[0].id");
        UUID partida = importado("PARTIDA", "jogo-1001");

        Clube outro = cenario.novoClube();
        Usuario analistaDoOutro = cenario.novoUsuario(outro.id(), Perfil.ANALISTA);
        mvc.perform(get("/api/v1/fatos").header("Authorization", bearer(mvc, analistaDoOutro)))
                .andExpect(jsonPath("$.totalItens").value(0));
        mvc.perform(get("/api/v1/fatos/" + id).header("Authorization", bearer(mvc, analistaDoOutro)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/fatos/origens?item=" + partida).header("Authorization", bearer(mvc, analistaDoOutro)))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void coletaInvalidaNaoGeraFato() throws Exception {
        UUID fonte = cadastrarFonte("Fonte estranha", "OFICIAL");
        conector.quando(fonte, c -> bruto("{\"partidas\":[{\"id\":\"x\"}]}"));
        aguardarImportacao(coletar().id());
        assertThat(fatos()).isZero();
        mvc.perform(post("/api/v1/fatos").header("Authorization", bearer(mvc, gestor)))
                .andExpect(status().isMethodNotAllowed());
    }

    private String rodada(String nomeParecido) {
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
                    .replace(
                            "{{futuro}}",
                            Instant.now()
                                    .plus(5, ChronoUnit.DAYS)
                                    .truncatedTo(ChronoUnit.MINUTES)
                                    .toString())
                    .replace("{{clube}}", nomeDoTime(clube.timeId()))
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
        return new DadoBruto(
                json.getBytes(StandardCharsets.UTF_8), "application/json", "https://fonte.teste/rodada?apikey=SEGREDO");
    }

    private ColetaBruta coletar() {
        return coletar(1).getFirst();
    }

    private List<ColetaBruta> coletar(int fontes) {
        cenario.novaPartida(
                competicao,
                12,
                Instant.now().plus(Duration.ofHours(1)).truncatedTo(ChronoUnit.MINUTES),
                clube.timeId(),
                cenario.novoTime().id());
        List<ColetaBruta> feitas = coletas.coletarDevidas(clube.id());
        assertThat(feitas).hasSize(fontes);
        return feitas;
    }

    private List<ColetaBruta> coletarTodas() {
        cenario.novaPartida(
                competicao,
                12,
                Instant.now().plus(Duration.ofHours(1)).truncatedTo(ChronoUnit.MINUTES),
                clube.timeId(),
                cenario.novoTime().id());
        return coletas.coletarDevidas(clube.id());
    }

    private void aguardarImportacao(UUID coletaId) throws InterruptedException {
        Instant limite = Instant.now().plusSeconds(20);
        while (Instant.now().isBefore(limite)) {
            Long feitas = cenario.noClube(
                    clube.id(),
                    () -> jdbc.queryForObject(
                            "SELECT count(*) FROM importacao_coleta WHERE coleta_id = ?", Long.class, coletaId));
            if (feitas != null && feitas > 0) {
                return;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("coleta " + coletaId + " não foi importada");
    }

    private long fatos() {
        return cenario.noClube(
                clube.id(), () -> jdbc.queryForObject("SELECT count(*) FROM fato_verificado", Long.class));
    }

    private UUID importado(String tipo, String idExterno) {
        return cenario.noClube(
                clube.id(),
                () -> jdbc.queryForObject(
                        "SELECT entidade_id FROM equivalencia_externa WHERE tipo = ? AND id_externo = ?",
                        UUID.class,
                        tipo,
                        idExterno));
    }

    private UUID cadastrarFonte(String nome, String tipo) throws Exception {
        String resposta = mvc.perform(post("/api/v1/fontes")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"%s","tipo":"%s","url":"https://fonte.teste","conector":"teste","direitoDeColetaConfirmado":true,\
                                "pesoDeConfianca":0.9,"modoDeUso":"ALIMENTA_RELATORIO","ativa":true,\
                                "antecedenciasMin":[120]}""".formatted(nome, tipo)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return UUID.fromString(JsonPath.read(resposta, "$.id"));
    }
}
