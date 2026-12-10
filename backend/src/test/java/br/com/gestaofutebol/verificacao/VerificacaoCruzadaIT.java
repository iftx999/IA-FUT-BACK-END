package br.com.gestaofutebol.verificacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.elenco.dominio.Posicao;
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
import br.com.gestaofutebol.suporte.FilaDeEventos;
import br.com.gestaofutebol.suporte.IaProgramavel;
import br.com.gestaofutebol.suporte.ServidorDeFeeds;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Do fato candidato (texto do feed, IA programável) ao fato promovido, contestado ou em conflito, com
 * alerta ao analista e histórico (T023). Nenhum LLM é chamado.
 */
@TesteDeIntegracao
class VerificacaoCruzadaIT {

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

    @Autowired
    FilaDeEventos fila;

    private Clube clube;
    private String nomeDoClube;
    private Competicao competicao;
    private Usuario analista;

    @BeforeEach
    void preparar() {
        clube = cenario.novoClube();
        nomeDoClube = jdbc.queryForObject("SELECT nome FROM time_futebol WHERE id = ?", String.class, clube.timeId());
        competicao = cenario.novaCompeticao(clube.id());
        analista = cenario.novoUsuario(clube.id(), Perfil.ANALISTA);
        cenario.novoAtleta(clube.id(), "Diego Rocha", Posicao.ZAGUEIRO);
        // A IA devolve o fato que o título pede ("LESAO em jornal-a.teste"...); o corpo é o trecho.
        ia.extrairCom(p -> {
            String[] partes = p.texto().split("\n\n", 2);
            String tipo = partes[0].strip().split(" ")[0];
            String trecho = partes[1].strip();
            return new FatosExtraidos(
                    List.of(new FatoExtraido(
                            tipo, "Diego Rocha", nomeDoClube, "Diego Rocha: " + tipo, null, trecho, "AFIRMADO")),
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
    void duas_fontes_independentes_confirmam_e_a_terceira_republicada_nao_conta() {
        FonteDados a = fonte("Jornal A", TipoDeFonte.IMPRENSA);
        FonteDados b = fonte("Jornal B", TipoDeFonte.IMPRENSA);
        FonteDados c = fonte("Portal C", TipoDeFonte.IMPRENSA);

        publicar(a, "jornal-a.teste", "LESAO", "Diego Rocha sentiu a coxa e está fora.");
        assertThat(fatoDa(a).get("confianca")).isEqualTo("RUMOR");

        // C republica a matéria de A: mesmo trecho, outro site.
        publicar(c, "portal-c.teste", "LESAO", "Diego Rocha sentiu a coxa e está fora.");
        assertThat(fatoDa(a).get("confianca")).as("republicação não confirma").isEqualTo("RUMOR");
        assertThat(fatoDa(c).get("fontes_independentes")).isEqualTo(1);

        publicar(b, "jornal-b.teste", "LESAO", "Departamento médico vetou Diego Rocha.");
        for (FonteDados f : List.of(a, b, c)) {
            assertThat(fatoDa(f).get("confianca")).isEqualTo("CONFIRMADO_POR_VARIAS");
            assertThat(fatoDa(f).get("fontes_independentes")).isEqualTo(2);
            assertThat(fatoDa(f).get("situacao")).isEqualTo("VIGENTE");
        }
    }

    @Test
    void fontes_opostas_ficam_em_conflito_alertam_o_analista_e_o_historico_conta_a_mudanca() throws Exception {
        FonteDados a = fonte("Jornal A", TipoDeFonte.IMPRENSA);
        FonteDados b = fonte("Jornal B", TipoDeFonte.IMPRENSA);
        publicar(a, "jornal-a.teste", "LESAO", "Diego Rocha está fora do clássico.");
        publicar(b, "jornal-b.teste", "RETORNO", "Diego Rocha treinou normalmente e joga.");

        assertThat(fatoDa(a).get("situacao")).isEqualTo("EM_CONFLITO");
        assertThat(fatoDa(b).get("situacao")).isEqualTo("EM_CONFLITO");
        fila.aguardarAlertas(clube.id());
        Map<String, Object> alerta = cenario.noClube(
                clube.id(),
                () -> jdbc.queryForMap(
                        "SELECT titulo, mensagem FROM notificacao WHERE usuario_id = ? AND tipo = 'FONTES_EM_CONFLITO'",
                        analista.id()));
        assertThat(alerta.get("titulo")).isEqualTo("Fontes em conflito: situação de Diego Rocha");
        assertThat((String) alerta.get("mensagem"))
                .contains("Jornal A: indisponível", "Jornal B: disponível")
                .doesNotContain("lesão", "coxa", "treinou");

        String token = Autenticacao.bearer(mvc, analista);
        mvc.perform(get("/api/v1/fatos").param("situacao", "EM_CONFLITO").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(2)))
                .andExpect(jsonPath("$.itens[0].selo").value("NAO_CONFIRMADO"));
        UUID idDeA = (UUID) fatoDa(a).get("id");
        mvc.perform(get("/api/v1/fatos/{id}", idDeA).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fato.situacao").value("EM_CONFLITO"))
                .andExpect(jsonPath("$.relacionados", hasSize(1)))
                .andExpect(jsonPath("$.relacionados[0].fonte.nome").value("Jornal B"))
                .andExpect(jsonPath("$.historico[*].evento")
                        .value(org.hamcrest.Matchers.contains("REGISTRADO", "REAVALIADO")))
                .andExpect(jsonPath("$.historico[1].detalhe").value("Fontes dizem coisas opostas"));
    }

    @Test
    void fonte_oficial_contesta_a_imprensa() {
        FonteDados oficial = fonte("Site do clube", TipoDeFonte.OFICIAL);
        FonteDados imprensa = fonte("Jornal A", TipoDeFonte.IMPRENSA);
        publicar(imprensa, "jornal-a.teste", "LESAO", "Diego Rocha deve desfalcar o time.");
        publicar(oficial, "clube.teste", "RETORNO", "Diego Rocha está liberado pelo departamento médico.");

        assertThat(fatoDa(oficial).get("confianca")).isEqualTo("OFICIAL");
        assertThat(fatoDa(oficial).get("situacao")).isEqualTo("VIGENTE");
        assertThat(fatoDa(imprensa).get("confianca")).isEqualTo("RUMOR");
        assertThat(fatoDa(imprensa).get("situacao")).isEqualTo("CONTESTADO");
        fila.aguardarAlertas(clube.id());
        assertThat(cenario.noClube(
                        clube.id(),
                        () -> jdbc.queryForObject(
                                "SELECT count(*) FROM notificacao WHERE tipo = 'FONTES_EM_CONFLITO'", Long.class)))
                .as("oficial decide: não há conflito para o analista")
                .isZero();
    }

    @Test
    void desativar_a_fonte_marca_para_reavaliacao_e_desfaz_a_confirmacao() throws Exception {
        FonteDados a = fonte("Jornal A", TipoDeFonte.IMPRENSA);
        FonteDados b = fonte("Jornal B", TipoDeFonte.IMPRENSA);
        publicar(a, "jornal-a.teste", "LESAO", "Diego Rocha está fora.");
        publicar(b, "jornal-b.teste", "LESAO", "Diego Rocha não enfrenta o rival.");
        assertThat(fatoDa(a).get("confianca")).isEqualTo("CONFIRMADO_POR_VARIAS");

        Usuario gestor = cenario.novoUsuario(clube.id(), Perfil.GESTOR);
        mvc.perform(put("/api/v1/fontes/{id}/situacao", b.id())
                        .header("Authorization", Autenticacao.bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ativa\": false}"))
                .andExpect(status().isOk());

        assertThat(fatoDa(b).get("reavaliar")).isEqualTo(true);
        assertThat(fatoDa(b).get("id"))
                .as("o fato da fonte desativada não é apagado")
                .isNotNull();
        assertThat(fatoDa(a).get("confianca")).isEqualTo("RUMOR");
        List<String> eventos = cenario.noClube(
                clube.id(),
                () -> jdbc.queryForList(
                        "SELECT evento FROM fato_historico WHERE fato_id = ? ORDER BY ocorrido_em, id",
                        String.class,
                        fatoDa(b).get("id")));
        assertThat(eventos).contains("REGISTRADO", "FONTE");
        mvc.perform(get("/api/v1/fatos/{id}", fatoDa(a).get("id"))
                        .header("Authorization", Autenticacao.bearer(mvc, analista)))
                .andExpect(jsonPath("$.historico[*].detalhe", hasItem("Confirmado por 2 fontes independentes")))
                .andExpect(jsonPath("$.historico[-1].detalhe").value("Uma só origem"));
    }

    private FonteDados fonte(String nome, TipoDeFonte tipo) {
        return cenario.noClube(
                clube.id(),
                () -> fontes.salvar(new FonteDados(
                        UUID.randomUUID(),
                        clube.id(),
                        nome,
                        tipo,
                        FEEDS.url("/verificacao/" + UUID.randomUUID() + ".xml"),
                        "rss",
                        new BigDecimal(tipo == TipoDeFonte.OFICIAL ? "0.95" : "0.40"),
                        ModoDeUso.SO_ALERTAR,
                        true,
                        List.of(Duration.ofHours(24)))));
    }

    /** Uma matéria no feed da fonte, coletada e extraída. O título diz o tipo do fato. */
    private void publicar(FonteDados fonte, String site, String tipo, String trecho) {
        String caminho = fonte.url().substring(fonte.url().indexOf("/verificacao/"));
        FEEDS.responder(caminho, 200, "application/rss+xml", """
                <?xml version="1.0" encoding="UTF-8"?>
                <rss version="2.0"><channel><title>%s</title>
                <item><title>%s</title><link>https://%s/materia/%s</link><description>%s</description></item>
                </channel></rss>
                """.formatted(
                        fonte.nome(), tipo + " em " + site, site, UUID.randomUUID(), trecho));
        UUID partida = cenario.novaPartida(
                        competicao,
                        1,
                        Instant.now().plus(Duration.ofHours(30)).truncatedTo(ChronoUnit.MINUTES),
                        clube.timeId(),
                        cenario.novoTime().id())
                .id();
        long antes = textos(fonte);
        coletas.coletarAgora(clube.id(), fonte.id(), partida);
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

    /** O fato vigente mais recente da fonte (ou o único). */
    private Map<String, Object> fatoDa(FonteDados fonte) {
        return cenario.noClube(
                clube.id(),
                () -> jdbc.queryForMap(
                        "SELECT * FROM fato_verificado WHERE fonte_id = ? ORDER BY referencia_em DESC, id LIMIT 1",
                        fonte.id()));
    }
}
