package br.com.gestaofutebol.adversario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.Placar;
import br.com.gestaofutebol.calendario.dominio.SituacaoPartida;
import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.extracao.aplicacao.ExtratorDeFatos;
import br.com.gestaofutebol.ia.dominio.FatosExtraidos;
import br.com.gestaofutebol.ia.dominio.FatosExtraidos.FatoExtraido;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * T024: dossiê do adversário gerado das partidas e fatos do banco, com a origem de cada número, "sem
 * dado" no que as fontes não entregam e uma versão nova a cada geração. Números conferidos à mão.
 */
@TesteDeIntegracao
class DossieDoAdversarioIT {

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
    void gera_o_dossie_das_partidas_e_fatos_do_banco_com_origem_e_versao() throws Exception {
        FonteDados jornal = fonte("Jornal A");
        FonteDados portal = fonte("Portal B");
        publicar(jornal, "LESAO|Carlos Mendes|", "Carlos Mendes sentiu a coxa e desfalca o rival.");
        publicar(portal, "PROVAVEL_ESCALACAO||4-3-3", "O técnico deve manter o 4-3-3 contra o líder.");
        String token = Autenticacao.bearer(mvc, analista);

        String corpo = mvc.perform(
                        post("/api/v1/partidas/{id}/dossies", proxima.id()).header("Authorization", token))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.startsWith("/api/v1/dossies/")))
                .andExpect(jsonPath("$.versao").value(1))
                .andExpect(jsonPath("$.formato").value(1))
                .andExpect(jsonPath("$.adversarioId").value(rival.id().toString()))
                .andExpect(jsonPath("$.adversarioNome").value(rival.nome()))
                // Forma: do mais recente, só da competição e antes da partida.
                .andExpect(jsonPath("$.forma.valor[*].partidaId")
                        .value(contains(
                                j3.id().toString(), j2.id().toString(), j1.id().toString())))
                .andExpect(jsonPath("$.forma.valor[*].resultado").value(contains("DERROTA", "EMPATE", "VITORIA")))
                .andExpect(jsonPath("$.forma.valor[0].oponenteNome").value(terceiro.nome()))
                .andExpect(jsonPath("$.forma.origens[?(@.tipo=='PARTIDA')].id")
                        .value(contains(
                                j3.id().toString(), j2.id().toString(), j1.id().toString())))
                // Geral: 3 jogos, 1V 1E 1D, 3 gols pró (2+1+0), 4 contra (0+1+3).
                .andExpect(jsonPath("$.geral.valor.jogos").value(3))
                .andExpect(jsonPath("$.geral.valor.vitorias").value(1))
                .andExpect(jsonPath("$.geral.valor.empates").value(1))
                .andExpect(jsonPath("$.geral.valor.derrotas").value(1))
                .andExpect(jsonPath("$.geral.valor.golsPro").value(3))
                .andExpect(jsonPath("$.geral.valor.golsContra").value(4))
                .andExpect(jsonPath("$.geral.valor.mediaGolsPro").value(1.00))
                .andExpect(jsonPath("$.geral.valor.mediaGolsContra").value(1.33))
                // Em casa: J1 e J3 (2 pró, 3 contra); fora: J2.
                .andExpect(jsonPath("$.comoMandante.valor.jogos").value(2))
                .andExpect(jsonPath("$.comoMandante.valor.golsContra").value(3))
                .andExpect(jsonPath("$.comoMandante.valor.mediaGolsContra").value(1.50))
                .andExpect(jsonPath("$.comoVisitante.valor.jogos").value(1))
                .andExpect(jsonPath("$.comoVisitante.valor.empates").value(1))
                .andExpect(
                        jsonPath("$.comoVisitante.origens[0].id").value(j2.id().toString()))
                // Formação citada pela imprensa, com o fato de origem.
                .andExpect(jsonPath("$.formacoes.valor.maisUsada.formacao").value("4-3-3"))
                .andExpect(jsonPath("$.formacoes.valor.maisUsada.citacoes").value(1))
                .andExpect(jsonPath("$.formacoes.origens", hasSize(1)))
                .andExpect(jsonPath("$.formacoes.origens[0].tipo").value("FATO"))
                // O que as fontes não entregam: "sem dado", sem valor.
                .andExpect(jsonPath("$.maisUtilizados.valor").value(nullValue()))
                .andExpect(jsonPath("$.maisUtilizados.semDado").isString())
                .andExpect(jsonPath("$.jogadores", hasSize(1)))
                .andExpect(jsonPath("$.jogadores[0].nome").value("Carlos Mendes"))
                .andExpect(jsonPath("$.jogadores[0].status.valor.situacao").value("LESIONADO"))
                .andExpect(jsonPath("$.jogadores[0].status.valor.selo").value("NAO_CONFIRMADO"))
                .andExpect(jsonPath("$.jogadores[0].status.origens[0].tipo").value("FATO"))
                .andExpect(jsonPath("$.jogadores[0].minutos.valor").value(nullValue()))
                .andExpect(jsonPath("$.jogadores[0].minutos.semDado").isString())
                .andReturn()
                .getResponse()
                .getContentAsString();

        // Toda origem de fato aponta para um fato do clube.
        List<String> fatosCitados = JsonPath.read(corpo, "$..origens[?(@.tipo=='FATO')].id");
        assertThat(fatosCitados).isNotEmpty();
        for (String fato : fatosCitados) {
            mvc.perform(get("/api/v1/fatos/{id}", fato).header("Authorization", token))
                    .andExpect(status().isOk());
        }
        String primeira = JsonPath.read(corpo, "$.id");

        // Gerar de novo cria a versão 2 e mantém a 1.
        mvc.perform(post("/api/v1/partidas/{id}/dossies", proxima.id()).header("Authorization", token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.versao").value(2));
        Usuario comissao = cenario.novoUsuario(clube.id(), Perfil.COMISSAO_TECNICA);
        String daComissao = Autenticacao.bearer(mvc, comissao);
        mvc.perform(get("/api/v1/partidas/{id}/dossies", proxima.id()).header("Authorization", daComissao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItens").value(2))
                .andExpect(jsonPath("$.itens[*].versao").value(contains(2, 1)))
                .andExpect(jsonPath("$.itens[*].adversarioNome").value(hasItem(rival.nome())));
        mvc.perform(get("/api/v1/dossies/{id}", primeira).header("Authorization", daComissao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.versao").value(1))
                .andExpect(jsonPath("$.geral.valor.jogos").value(3));

        // Médico e preparação não leem; outro clube não enxerga.
        for (Perfil sem : List.of(Perfil.MEDICO, Perfil.PREPARACAO_FISICA)) {
            mvc.perform(get("/api/v1/dossies/{id}", primeira)
                            .header("Authorization", Autenticacao.bearer(mvc, cenario.novoUsuario(clube.id(), sem))))
                    .andExpect(status().isForbidden());
        }
        Clube outro = cenario.novoClube();
        String deOutro = Autenticacao.bearer(mvc, cenario.novoUsuario(outro.id(), Perfil.GESTOR));
        mvc.perform(get("/api/v1/dossies/{id}", primeira).header("Authorization", deOutro))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/partidas/{id}/dossies", proxima.id()).header("Authorization", deOutro))
                .andExpect(status().isNotFound());
        assertThat(cenario.noClube(
                        clube.id(),
                        () -> jdbc.queryForObject(
                                "SELECT count(*) FROM dossie_adversario WHERE partida_id = ?",
                                Long.class,
                                proxima.id())))
                .isEqualTo(2);
    }

    @Test
    void sem_jogos_nem_fatos_tudo_sai_sem_dado() throws Exception {
        Clube novo = cenario.novoClube();
        Competicao comp = cenario.novaCompeticao(novo.id());
        Time outro = cenario.novoTime();
        Partida estreia = cenario.novaPartida(
                comp,
                1,
                Instant.now().plus(Duration.ofDays(2)).truncatedTo(ChronoUnit.MINUTES),
                outro.id(),
                novo.timeId());
        Usuario gestor = cenario.novoUsuario(novo.id(), Perfil.GESTOR);

        mvc.perform(post("/api/v1/partidas/{id}/dossies", estreia.id())
                        .header("Authorization", Autenticacao.bearer(mvc, gestor)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.adversarioId").value(outro.id().toString()))
                .andExpect(jsonPath("$.forma.valor").value(nullValue()))
                .andExpect(jsonPath("$.forma.semDado").isString())
                .andExpect(jsonPath("$.forma.origens", hasSize(0)))
                .andExpect(jsonPath("$.geral.valor").value(nullValue()))
                .andExpect(jsonPath("$.comoMandante.semDado").isString())
                .andExpect(jsonPath("$.formacoes.semDado").isString())
                .andExpect(jsonPath("$.jogadores", hasSize(0)));
    }

    @Test
    void partida_sem_o_clube_nao_tem_adversario() throws Exception {
        Partida alheia = cenario.novaPartida(
                competicao,
                6,
                Instant.now().plus(Duration.ofDays(9)).truncatedTo(ChronoUnit.MINUTES),
                rival.id(),
                terceiro.id());
        mvc.perform(post("/api/v1/partidas/{id}/dossies", alheia.id())
                        .header("Authorization", Autenticacao.bearer(mvc, analista)))
                .andExpect(status().isBadRequest());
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
