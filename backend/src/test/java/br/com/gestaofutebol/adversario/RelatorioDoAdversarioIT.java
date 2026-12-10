package br.com.gestaofutebol.adversario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.Placar;
import br.com.gestaofutebol.calendario.dominio.SituacaoPartida;
import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.disciplina.dominio.TipoCartao;
import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Posicao;
import br.com.gestaofutebol.extracao.aplicacao.ExtratorDeFatos;
import br.com.gestaofutebol.ia.dominio.FatosExtraidos;
import br.com.gestaofutebol.ia.dominio.FatosExtraidos.FatoExtraido;
import br.com.gestaofutebol.ia.dominio.PedidoDeRelatorio;
import br.com.gestaofutebol.ia.dominio.RelatorioRedigido;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.ingestao.aplicacao.ColetaServico;
import br.com.gestaofutebol.ingestao.dominio.FonteDados;
import br.com.gestaofutebol.ingestao.dominio.FontesDeDados;
import br.com.gestaofutebol.ingestao.dominio.ModoDeUso;
import br.com.gestaofutebol.ingestao.dominio.TipoDeFonte;
import br.com.gestaofutebol.suporte.Autenticacao;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.IaProgramavel;
import br.com.gestaofutebol.suporte.ServidorDeFeeds;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * T025: relatório do adversário gerado de partidas, fatos de feed e elenco reais do banco de teste, com
 * selo e fonte em cada afirmação, "sem dado" no que falta, recusa quando o texto inventa número e
 * nenhum dado clínico no pedido ao LLM. Nenhum LLM é chamado (IaProgramavel).
 */
@TesteDeIntegracao
class RelatorioDoAdversarioIT {

    private static final ServidorDeFeeds FEEDS = ServidorDeFeeds.compartilhado();

    @Autowired
    MockMvc mvc;

    @Autowired
    Cenario cenario;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    FontesDeDados fontes;

    @Autowired
    ColetaServico coletas;

    @Autowired
    ExtratorDeFatos extrator;

    @Autowired
    IaProgramavel ia;

    private Clube clube;
    private Competicao competicao;
    private Time rival;
    private Time terceiro;
    private Partida proxima;
    private Partida j1;
    private Partida j2;
    private Partida j3;
    private Usuario analista;
    private Atleta lesionado;
    private Partida doClube;

    @BeforeEach
    void preparar() {
        clube = cenario.novoClube();
        competicao = cenario.novaCompeticao(clube.id());
        rival = cenario.novoTime();
        terceiro = cenario.novoTime();
        analista = cenario.novoUsuario(clube.id(), Perfil.ANALISTA);
        Instant agora = Instant.now().truncatedTo(ChronoUnit.MINUTES);

        // Do ponto de vista do rival: J1 vitória em casa (2x0), J2 empate fora (1x1), J3 derrota em casa (0x3).
        j1 = encerrada(1, agora.minus(Duration.ofDays(20)), rival, terceiro, 2, 0);
        j2 = encerrada(2, agora.minus(Duration.ofDays(13)), clube.timeId(), rival.id(), 1, 1);
        j3 = encerrada(3, agora.minus(Duration.ofDays(6)), rival, terceiro, 0, 3);
        doClube = encerrada(1, agora.minus(Duration.ofDays(17)), clube.timeId(), terceiro.id(), 1, 0);
        proxima = cenario.novaPartida(competicao, 4, agora.plus(Duration.ofHours(30)), clube.timeId(), rival.id());
        // Não entram: jogo futuro do rival e jogo dele em outra competição.
        cenario.novaPartida(competicao, 5, agora.plus(Duration.ofDays(8)), rival.id(), terceiro.id());
        Competicao copa = cenario.novaCompeticao(clube.id());
        Partida daCopa = cenario.novaPartida(copa, 1, agora.minus(Duration.ofDays(3)), rival.id(), terceiro.id());
        cenario.resultado(daCopa, SituacaoPartida.ENCERRADA, new Placar(5, 0));

        // A IA devolve o que o título da matéria pede: "TIPO|atleta|valor".
        ia.extrairCom(p -> {
            String[] partes = p.texto().split("\n\n", 2);
            String[] titulo = partes[0].strip().split("\\|", -1);
            String atleta = titulo[1].isBlank() ? null : titulo[1];
            String valor = titulo[2].isBlank() ? null : titulo[2];
            return new FatosExtraidos(
                    List.of(new FatoExtraido(
                            titulo[0],
                            atleta,
                            rival.nome(),
                            rival.nome() + ": " + titulo[0],
                            valor,
                            partes[1].strip(),
                            "AFIRMADO")),
                    "simulado",
                    "extrair-fatos@v2",
                    1);
        });
    }

    @AfterEach
    void limpar() {
        ia.limpar();
    }

    @Test
    void gera_o_relatorio_com_selo_e_fonte_em_cada_afirmacao_sem_dado_clinico_no_pedido() throws Exception {
        prepararConfronto();
        String token = Autenticacao.bearer(mvc, analista);

        String corpo = mvc.perform(
                        post("/api/v1/partidas/{id}/relatorios", proxima.id()).header("Authorization", token))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.startsWith("/api/v1/relatorios/")))
                .andExpect(jsonPath("$.versao").value(1))
                .andExpect(jsonPath("$.dossieVersao").value(1))
                .andExpect(jsonPath("$.adversarioNome").value(rival.nome()))
                .andExpect(jsonPath("$.modelo").value("simulado"))
                .andExpect(jsonPath("$.versaoPrompt").value("gerar-relatorio@v2"))
                .andExpect(jsonPath("$.secoes[*].codigo")
                        .value(contains("CARTOES", "LESOES", "ESCALACAO", "COMO_JOGA", "BOLA_PARADA", "CRUZAMENTO")))
                // Cartões: o pendurado do clube; o que falta do adversário é "sem dado".
                .andExpect(jsonPath("$.secoes[0].afirmacoes[*].texto")
                        .value(hasItem("Seu time: Renan Sá está pendurado: mais um amarelo e cumpre suspensão.")))
                .andExpect(jsonPath("$.secoes[0].semDado[*]")
                        .value(hasItem(org.hamcrest.Matchers.startsWith("Pendurados do adversário: sem dado."))))
                // Lesões do adversário vindas da imprensa: não confirmado.
                .andExpect(
                        jsonPath("$.secoes[1].afirmacoes[0].texto").value("Adversário: Carlos Mendes está lesionado."))
                .andExpect(jsonPath("$.secoes[1].afirmacoes[0].selo").value("NAO_CONFIRMADO"))
                .andExpect(jsonPath("$.secoes[1].afirmacoes[0].rotuloDoSelo").value("Não confirmado"))
                .andExpect(jsonPath("$.secoes[2].afirmacoes[0].texto")
                        .value("Formação mais citada pelas fontes: 4-3-3 (1 citação)."))
                // Números do dossiê: 3 jogos, 1V 1E 1D, 3 pró e 4 contra.
                .andExpect(jsonPath("$.secoes[3].afirmacoes[*].texto")
                        .value(hasItem("Na competição: 3 jogos, 1 vitória, 1 empate e 1 derrota; 3 gols pró (1,00"
                                + " por jogo) e 4 contra (1,33 por jogo).")))
                // Resultados lançados à mão (sem fonte): não confirmados.
                .andExpect(jsonPath("$.secoes[3].afirmacoes[*].selo", everyItem(is("NAO_CONFIRMADO"))))
                .andExpect(jsonPath("$.secoes[5].afirmacoes[*].texto")
                        .value(contains(
                                "Seu time: Marcos Lima (zagueiro) está lesionado. Nenhum outro atleta da posição está"
                                        + " disponível.",
                                "Seu time: Renan Sá (volante) está pendurado: mais um amarelo e cumpre suspensão.")))
                .andExpect(jsonPath("$.itens[?(@.id=='X1')].tipo").value(contains("RISCO")))
                .andExpect(jsonPath("$.itens[?(@.id=='X2')].tipo").value(contains("ATENCAO")))
                .andExpect(jsonPath("$.secoes[5].semDado[*]")
                        .value(hasItem(org.hamcrest.Matchers.startsWith("Confrontos diretos: sem dado."))))
                .andExpect(jsonPath("$.secoes[5].afirmacoes[0].selo").value("CONFIRMADO_OFICIAL"))
                .andExpect(jsonPath("$.secoes[*].afirmacoes[*].itens", everyItem(not(empty()))))
                .andExpect(jsonPath("$.fatosCitados", hasSize(2)))
                .andReturn()
                .getResponse()
                .getContentAsString();

        // Toda afirmação cita itens que existem, e todo item de fato aponta para um fato do clube.
        List<String> citados = JsonPath.read(corpo, "$.secoes[*].afirmacoes[*].itens[*]");
        List<String> itens = JsonPath.read(corpo, "$.itens[*].id");
        assertThat(itens).containsAll(citados);
        List<String> fatos = JsonPath.read(corpo, "$.itens[*].origens[?(@.tipo=='FATO')].id");
        for (String fato : fatos) {
            mvc.perform(get("/api/v1/fatos/{id}", fato).header("Authorization", token))
                    .andExpect(status().isOk());
        }
        List<String> atletas = JsonPath.read(corpo, "$.itens[*].origens[?(@.tipo=='ATLETA')].id");
        assertThat(atletas).contains(lesionado.id().toString());

        // O pedido ao LLM leva o status do elenco, nunca o tipo da lesão.
        PedidoDeRelatorio pedido = ia.pedidosDeRelatorio().getFirst();
        String enviado = pedido.toString();
        assertThat(enviado).contains("Marcos Lima (zagueiro) está lesionado").doesNotContain("ligamento", "Ligamento");
        assertThat(pedido.secoes())
                .extracting(PedidoDeRelatorio.SecaoDoPedido::codigo)
                .hasSize(5);
        assertThat(contar("relatorio_adversario")).isEqualTo(1);
        assertThat(contar("dossie_adversario")).isEqualTo(1);
    }

    @Test
    void numero_alterado_pelo_llm_recusa_e_nada_e_publicado() throws Exception {
        prepararConfronto();
        // Troca o 4 dos gols sofridos por 5: o número não está no item citado.
        ia.relatarCom(p -> {
            RelatorioRedigido certo = IaProgramavel.RASCUNHO_LITERAL.apply(p);
            return new RelatorioRedigido(
                    certo.secoes().stream()
                            .map(s -> new RelatorioRedigido.Secao(
                                    s.codigo(),
                                    s.paragrafos().stream()
                                            .map(par -> new RelatorioRedigido.Paragrafo(
                                                    par.texto().replace("e 4 contra", "e 5 contra"), par.citacoes()))
                                            .toList()))
                            .toList(),
                    certo.modelo(),
                    certo.versaoPrompt(),
                    certo.tentativas());
        });

        mvc.perform(post("/api/v1/partidas/{id}/relatorios", proxima.id())
                        .header("Authorization", Autenticacao.bearer(mvc, analista)))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.title").value("Resposta da IA rejeitada"))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("Nada foi publicado")));
        assertThat(contar("relatorio_adversario")).isZero();
    }

    @Test
    void versoes_perfis_e_isolamento() throws Exception {
        String token = Autenticacao.bearer(mvc, analista);
        String primeira = JsonPath.read(
                mvc.perform(post("/api/v1/partidas/{id}/relatorios", proxima.id())
                                .header("Authorization", token))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.id");
        mvc.perform(post("/api/v1/partidas/{id}/relatorios", proxima.id()).header("Authorization", token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.versao").value(2))
                .andExpect(jsonPath("$.dossieVersao").value(2));

        String daComissao = Autenticacao.bearer(mvc, cenario.novoUsuario(clube.id(), Perfil.COMISSAO_TECNICA));
        mvc.perform(get("/api/v1/partidas/{id}/relatorios", proxima.id()).header("Authorization", daComissao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens[*].versao").value(contains(2, 1)));
        mvc.perform(get("/api/v1/relatorios/{id}", primeira).header("Authorization", daComissao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.versao").value(1));
        for (Perfil sem : List.of(Perfil.MEDICO, Perfil.PREPARACAO_FISICA)) {
            mvc.perform(get("/api/v1/relatorios/{id}", primeira)
                            .header("Authorization", Autenticacao.bearer(mvc, cenario.novoUsuario(clube.id(), sem))))
                    .andExpect(status().isForbidden());
        }
        String deOutro =
                Autenticacao.bearer(mvc, cenario.novoUsuario(cenario.novoClube().id(), Perfil.GESTOR));
        mvc.perform(get("/api/v1/relatorios/{id}", primeira).header("Authorization", deOutro))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/partidas/{id}/relatorios", proxima.id()).header("Authorization", deOutro))
                .andExpect(status().isNotFound());
    }

    @Test
    void fontes_de_cada_afirmacao_e_o_que_mudou_entre_versoes() throws Exception {
        prepararConfronto();
        String token = Autenticacao.bearer(mvc, analista);
        String v1 = gerar(token);
        publicar(fonte("Portal C"), "PROVAVEL_ESCALACAO||4-4-2", "Novidade: o rival vai de 4-4-2 no domingo.");
        String v2 = gerar(token);
        String daComissao = Autenticacao.bearer(mvc, cenario.novoUsuario(clube.id(), Perfil.COMISSAO_TECNICA));

        // Fontes: fatos com a fonte e a URL pública, partidas com placar e o atleta do clube só com o nome.
        mvc.perform(get("/api/v1/relatorios/{id}/fontes", v1).header("Authorization", daComissao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fatos[*].fonte", hasItem("Jornal A")))
                .andExpect(jsonPath("$.fatos[?(@.fonte=='Jornal A')].url", everyItem(not(empty()))))
                .andExpect(
                        jsonPath("$.fatos[?(@.fonte=='Jornal A')].rotuloDoSelo").value(hasItem("Não confirmado")))
                .andExpect(jsonPath("$.partidas[?(@.id=='" + j1.id() + "')].golsMandante")
                        .value(hasItem(2)))
                .andExpect(jsonPath("$.partidas[?(@.id=='" + j1.id() + "')].mandante")
                        .value(hasItem(rival.nome())))
                .andExpect(jsonPath("$.atletas[*].nome", hasItem("Marcos Lima")))
                .andExpect(content().string(not(org.hamcrest.Matchers.containsString("igamento"))));

        // A primeira versão não tem anterior; a segunda mostra a troca de formação como "mudou".
        mvc.perform(get("/api/v1/relatorios/{id}/mudancas", v1).header("Authorization", daComissao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.anteriorId").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.mudancas", empty()));
        mvc.perform(get("/api/v1/relatorios/{id}/mudancas", v2).header("Authorization", daComissao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.versao").value(2))
                .andExpect(jsonPath("$.anteriorVersao").value(1))
                .andExpect(jsonPath("$.mudancas[?(@.secao=='ESCALACAO' && @.tipo=='MUDOU')].texto")
                        .value(hasItem(org.hamcrest.Matchers.startsWith(
                                "Formação mais citada pelas fontes: 4-4-2 (1 citação)."))))
                .andExpect(jsonPath("$.mudancas[?(@.secao=='ESCALACAO' && @.tipo=='MUDOU')].anterior")
                        .value(hasItem("Formação mais citada pelas fontes: 4-3-3 (1 citação).")))
                .andExpect(jsonPath("$.mudancas[?(@.tipo=='MUDOU')].frase")
                        .value(hasItem(org.hamcrest.Matchers.startsWith("Possíveis escalações, agora: "))));
        // Comparar com a versão de outra partida não faz sentido.
        Partida outra = cenario.novaPartida(
                competicao, 6, Instant.now().plus(Duration.ofDays(12)), clube.timeId(), terceiro.id());
        String deOutra = JsonPath.read(
                mvc.perform(post("/api/v1/partidas/{id}/relatorios", outra.id()).header("Authorization", token))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.id");
        mvc.perform(get("/api/v1/relatorios/{id}/mudancas", v2)
                        .param("com", deOutra)
                        .header("Authorization", daComissao))
                .andExpect(status().isBadRequest());
    }

    @Test
    void gestor_libera_o_relatorio_para_outros_perfis() throws Exception {
        String v1 = gerar(Autenticacao.bearer(mvc, analista));
        String gestor = Autenticacao.bearer(mvc, cenario.novoUsuario(clube.id(), Perfil.GESTOR));
        String medico = Autenticacao.bearer(mvc, cenario.novoUsuario(clube.id(), Perfil.MEDICO));
        String preparacao = Autenticacao.bearer(mvc, cenario.novoUsuario(clube.id(), Perfil.PREPARACAO_FISICA));

        mvc.perform(get("/api/v1/relatorios/acesso").header("Authorization", gestor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perfisLiberados", empty()))
                .andExpect(jsonPath("$.liberaveis").value(contains("PREPARACAO_FISICA", "MEDICO")));
        mvc.perform(get("/api/v1/relatorios/{id}", v1).header("Authorization", medico))
                .andExpect(status().isForbidden());

        mvc.perform(put("/api/v1/relatorios/acesso")
                        .header("Authorization", gestor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"perfisLiberados\":[\"MEDICO\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perfisLiberados").value(contains("MEDICO")));

        mvc.perform(get("/api/v1/relatorios/{id}", v1).header("Authorization", medico))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/relatorios/{id}/fontes", v1).header("Authorization", medico))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/partidas/{id}/relatorios", proxima.id()).header("Authorization", medico))
                .andExpect(status().isOk());
        // Liberar a leitura não libera gerar, nem vale para quem não foi liberado.
        mvc.perform(post("/api/v1/partidas/{id}/relatorios", proxima.id()).header("Authorization", medico))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/relatorios/{id}", v1).header("Authorization", preparacao))
                .andExpect(status().isForbidden());
        // Quem já lê sempre não entra na regra.
        mvc.perform(put("/api/v1/relatorios/acesso")
                        .header("Authorization", gestor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"perfisLiberados\":[\"COMISSAO_TECNICA\"]}"))
                .andExpect(status().isBadRequest());
        // A regra é do clube: o médico de outro clube não ganha nada.
        mvc.perform(get("/api/v1/relatorios/{id}", v1)
                        .header(
                                "Authorization",
                                Autenticacao.bearer(
                                        mvc,
                                        cenario.novoUsuario(cenario.novoClube().id(), Perfil.MEDICO))))
                .andExpect(status().isForbidden());
    }

    @Test
    void comissao_descarta_uma_sugestao_e_o_registro_fica() throws Exception {
        prepararConfronto();
        String doAnalista = Autenticacao.bearer(mvc, analista);
        Usuario tecnico = cenario.novoUsuario(clube.id(), Perfil.COMISSAO_TECNICA);
        String daComissao = Autenticacao.bearer(mvc, tecnico);
        String v1 = gerar(doAnalista);

        mvc.perform(get("/api/v1/relatorios/{id}/descartes", v1).header("Authorization", doAnalista))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.descartes", empty()));
        // O analista lê, mas quem descarta é a comissão (ou o gestor).
        for (Perfil perfil : Perfil.values()) {
            if (perfil == Perfil.GESTOR || perfil == Perfil.COMISSAO_TECNICA) {
                continue;
            }
            String semPermissao = Autenticacao.bearer(mvc, cenario.novoUsuario(clube.id(), perfil));
            mvc.perform(descartar(v1, 1, "JA_CONSIDERADA", semPermissao)).andExpect(status().isForbidden());
            mvc.perform(delete("/api/v1/relatorios/{id}/descartes/1", v1).header("Authorization", semPermissao))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(descartar(v1, 1, "JA_CONSIDERADA", daComissao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.descartes", hasSize(1)))
                .andExpect(jsonPath("$.descartes[0].afirmacao").value(1))
                .andExpect(jsonPath("$.descartes[0].motivo").value("JA_CONSIDERADA"))
                .andExpect(jsonPath("$.descartes[0].descartadaPor").value(tecnico.nome()));
        // Repetir não duplica; sugestão que não existe e motivo fora da lista são recusados.
        mvc.perform(descartar(v1, 1, "OUTRO", daComissao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.descartes[0].motivo").value("JA_CONSIDERADA"));
        mvc.perform(descartar(v1, 99, "OUTRO", daComissao)).andExpect(status().isBadRequest());
        mvc.perform(descartar(v1, 0, "QUALQUER", daComissao)).andExpect(status().isBadRequest());
        assertThat(contar("sugestao_descartada")).isEqualTo(1);

        // Na versão seguinte, com os mesmos dados, continua descartada.
        String v2 = gerar(doAnalista);
        mvc.perform(get("/api/v1/relatorios/{id}/descartes", v2).header("Authorization", doAnalista))
                .andExpect(jsonPath("$.descartes[*].afirmacao").value(contains(1)));

        // Desfazer devolve a sugestão e mantém o histórico.
        mvc.perform(delete("/api/v1/relatorios/{id}/descartes/1", v2).header("Authorization", daComissao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.descartes", empty()));
        assertThat(contar("sugestao_descartada")).isEqualTo(1);

        String deOutro =
                Autenticacao.bearer(mvc, cenario.novoUsuario(cenario.novoClube().id(), Perfil.COMISSAO_TECNICA));
        mvc.perform(descartar(v1, 0, "OUTRO", deOutro)).andExpect(status().isNotFound());
    }

    @Test
    void cruzamento_usa_a_escalacao_salva_e_o_desempenho_dos_dois_times() throws Exception {
        prepararConfronto();
        // Três jogos em casa do clube e três fora do rival: a comparação de gols passa a ter amostra.
        Instant agora = Instant.now().truncatedTo(ChronoUnit.MINUTES);
        encerrada(1, agora.minus(Duration.ofDays(40)), clube.timeId(), terceiro.id(), 3, 0);
        encerrada(1, agora.minus(Duration.ofDays(41)), terceiro, rival, 2, 0);
        encerrada(1, agora.minus(Duration.ofDays(42)), terceiro, rival, 2, 0);
        List<UUID> onze = new java.util.ArrayList<>(List.of(lesionado.id()));
        for (int i = 0; i < 10; i++) {
            onze.add(cenario.novoAtleta(clube.id(), "Titular " + (char) ('A' + i), Posicao.MEIO_CAMPO)
                    .id());
        }
        String daComissao = Autenticacao.bearer(mvc, cenario.novoUsuario(clube.id(), Perfil.COMISSAO_TECNICA));
        mvc.perform(put("/api/v1/partidas/{id}/escalacao", proxima.id())
                        .header("Authorization", daComissao)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"formacao\":\"4-3-3\",\"reservas\":[],\"titulares\":[\""
                                + onze.stream()
                                        .map(UUID::toString)
                                        .collect(java.util.stream.Collectors.joining("\",\""))
                                + "\"]}"))
                .andExpect(status().isOk());

        String v1 = gerar(Autenticacao.bearer(mvc, analista));

        mvc.perform(get("/api/v1/relatorios/{id}", v1).header("Authorization", daComissao))
                .andExpect(jsonPath("$.itens[?(@.tipo=='RISCO')].descricao")
                        .value(hasItem("Escalação do seu time: Marcos Lima (zagueiro) está entre os titulares, mas está"
                                + " lesionado.")))
                // Em casa, 1x1, 1x0 e 3x0; o rival fora, 1x1, 0x2 e 0x2.
                .andExpect(jsonPath("$.itens[?(@.tipo=='VANTAGEM')].descricao")
                        .value(hasItem(
                                "Gols marcados por jogo: seu time, 1,67 como mandante (3 jogos); adversário, 0,33"
                                        + " como visitante (3 jogos).")));
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder descartar(
            String relatorio, int afirmacao, String motivo, String token) {
        return put("/api/v1/relatorios/{id}/descartes/{n}", relatorio, afirmacao)
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"motivo\":\"" + motivo + "\"}");
    }

    private String gerar(String token) throws Exception {
        return JsonPath.read(
                mvc.perform(post("/api/v1/partidas/{id}/relatorios", proxima.id())
                                .header("Authorization", token))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.id");
    }

    /** Matérias sobre o rival e o elenco do clube: um lesionado (com tipo de lesão) e um pendurado. */
    private void prepararConfronto() {
        publicar(fonte("Jornal A"), "LESAO|Carlos Mendes|", "Carlos Mendes sentiu a coxa e desfalca o rival.");
        publicar(fonte("Portal B"), "PROVAVEL_ESCALACAO||4-3-3", "O técnico deve manter o 4-3-3 contra o líder.");
        lesionado = cenario.novoAtleta(clube.id(), "Marcos Lima", Posicao.ZAGUEIRO);
        cenario.novaLesao(lesionado, "Ruptura do ligamento cruzado");
        Atleta renan = cenario.novoAtleta(clube.id(), "Renan Sá", Posicao.VOLANTE);
        cenario.novoCartao(j2, renan, TipoCartao.AMARELO);
        cenario.novoCartao(doClube, renan, TipoCartao.AMARELO);
    }

    private long contar(String tabela) {
        return cenario.noClube(
                clube.id(),
                () -> jdbc.queryForObject(
                        "SELECT count(*) FROM " + tabela + " WHERE partida_id = ?", Long.class, proxima.id()));
    }

    private Partida encerrada(int rodada, Instant quando, Time mandante, Time visitante, int gm, int gv) {
        return encerrada(rodada, quando, mandante.id(), visitante.id(), gm, gv);
    }

    private Partida encerrada(int rodada, Instant quando, UUID mandante, UUID visitante, int gm, int gv) {
        Partida p = cenario.novaPartida(competicao, rodada, quando, mandante, visitante);
        return cenario.resultado(p, SituacaoPartida.ENCERRADA, new Placar(gm, gv));
    }

    private FonteDados fonte(String nome) {
        return cenario.noClube(
                clube.id(),
                () -> fontes.salvar(new FonteDados(
                        UUID.randomUUID(),
                        clube.id(),
                        nome,
                        TipoDeFonte.IMPRENSA,
                        FEEDS.url("/dossie/" + UUID.randomUUID() + ".xml"),
                        "rss",
                        new BigDecimal("0.40"),
                        ModoDeUso.SO_ALERTAR,
                        true,
                        List.of(Duration.ofHours(24)))));
    }

    /** Uma matéria no feed da fonte, coletada para a próxima partida e extraída. */
    private void publicar(FonteDados fonte, String titulo, String trecho) {
        String caminho = fonte.url().substring(fonte.url().indexOf("/dossie/"));
        FEEDS.responder(
                caminho, 200, "application/rss+xml", """
                <?xml version="1.0" encoding="UTF-8"?>
                <rss version="2.0"><channel><title>%s</title>
                <item><title>%s</title><link>https://jornal.teste/materia/%s</link><description>%s</description></item>
                </channel></rss>
                """.formatted(fonte.nome(), titulo, UUID.randomUUID(), trecho));
        long antes = textos(fonte);
        coletas.coletarAgora(clube.id(), fonte.id(), proxima.id());
        Instant limite = Instant.now().plusSeconds(20);
        while (textos(fonte) == antes) {
            if (Instant.now().isAfter(limite)) {
                throw new AssertionError("a coleta da fonte " + fonte.nome() + " não chegou à extração");
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AssertionError(e);
            }
        }
        assertThat(extrator.extrairDoClube(clube.id()).fatos()).isEqualTo(1);
    }

    private long textos(FonteDados fonte) {
        return cenario.noClube(
                clube.id(),
                () -> jdbc.queryForObject(
                        "SELECT count(*) FROM texto_coletado WHERE fonte_id = ?", Long.class, fonte.id()));
    }
}
