package br.com.gestaofutebol.extracao;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Posicao;
import br.com.gestaofutebol.extracao.aplicacao.ExtratorDeFatos;
import br.com.gestaofutebol.ia.dominio.FatosExtraidos;
import br.com.gestaofutebol.ia.dominio.FatosExtraidos.FatoExtraido;
import br.com.gestaofutebol.ia.dominio.IaIndisponivelException;
import br.com.gestaofutebol.ia.dominio.RespostaDaIaRejeitadaException;
import br.com.gestaofutebol.ingestao.aplicacao.ColetaServico;
import br.com.gestaofutebol.ingestao.dominio.FonteDados;
import br.com.gestaofutebol.ingestao.dominio.FontesDeDados;
import br.com.gestaofutebol.ingestao.dominio.ModoDeUso;
import br.com.gestaofutebol.ingestao.dominio.TipoDeFonte;
import br.com.gestaofutebol.suporte.Cenario;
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
import org.springframework.jdbc.core.JdbcTemplate;

@TesteDeIntegracao
class ExtracaoDeFatosIT {

    private static final ServidorDeFeeds FEEDS = ServidorDeFeeds.compartilhado();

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
    private String nomeDoClube;
    private Competicao competicao;

    @BeforeEach
    void preparar() {
        clube = cenario.novoClube();
        nomeDoClube = jdbc.queryForObject("SELECT nome FROM time_futebol WHERE id = ?", String.class, clube.timeId());
        competicao = cenario.novaCompeticao(clube.id());
        ia.limpar();
    }

    @AfterEach
    void limpar() {
        ia.limpar();
    }

    @Test
    void fato_de_imprensa_entra_como_rumor_com_trecho_url_da_materia_e_nomes_ligados() {
        Atleta diego = cenario.novoAtleta(clube.id(), "Diego Rocha", Posicao.ZAGUEIRO);
        ia.extrairCom(p -> fatos(
                new FatoExtraido(
                        "LESAO",
                        "Diego Rocha",
                        nomeDoClube,
                        "Diego Rocha deixou o treino com dores.",
                        null,
                        "Diego Rocha deixou o treino com dores",
                        "AFIRMADO"),
                // Sem trecho: descartado.
                new FatoExtraido("RETORNO", "Outro", nomeDoClube, "Outro volta.", null, " ", "AFIRMADO")));
        FonteDados fonte = fonteRss(
                TipoDeFonte.IMPRENSA,
                "/feed-a.xml",
                item("a-1", "Zagueiro deixa o treino", "<p>Diego Rocha deixou o treino com dores na coxa.</p>"));

        coletarEsperandoTextos(fonte, 1);
        ExtratorDeFatos.Resumo resumo = extrator.extrairDoClube(clube.id());

        assertThat(resumo.fatos()).isEqualTo(1);
        assertThat(ia.pedidos()).singleElement().satisfies(p -> {
            assertThat(p.texto()).startsWith("Zagueiro deixa o treino").contains("Diego Rocha deixou o treino");
            assertThat(p.texto()).doesNotContain("<p>");
            assertThat(p.fonte().tipo()).isEqualTo("IMPRENSA");
        });
        Map<String, Object> fato = unico("SELECT * FROM fato_verificado WHERE fonte_id = ?", fonte.id());
        assertThat(fato.get("tipo")).isEqualTo("LESAO_INFORMADA");
        assertThat(fato.get("confianca")).isEqualTo("RUMOR");
        assertThat(fato.get("url")).isEqualTo("https://jornal.teste/materia/a-1");
        assertThat(fato.get("entidade_id")).isEqualTo(diego.id());
        assertThat(fato.get("valor").toString())
                .contains("\"trecho\": \"Diego Rocha deixou o treino com dores\"")
                .contains("\"certeza\": \"AFIRMADO\"");
        Map<String, Object> texto = unico("SELECT * FROM texto_coletado WHERE fonte_id = ?", fonte.id());
        assertThat(texto.get("situacao")).isEqualTo("EXTRAIDO");
        assertThat(texto.get("texto"))
                .as("o texto não fica guardado depois da extração")
                .isNull();
        assertThat(texto.get("versao_prompt")).isEqualTo("extrair-fatos@v2");
    }

    @Test
    void fonte_oficial_gera_oficial_mas_o_especulado_fica_rumor() {
        ia.extrairCom(p -> fatos(
                new FatoExtraido(
                        "SUSPENSAO",
                        null,
                        nomeDoClube,
                        "Lateral cumpre suspensão.",
                        null,
                        "O lateral cumpre suspensão",
                        "AFIRMADO"),
                new FatoExtraido(
                        "PROVAVEL_ESCALACAO",
                        null,
                        nomeDoClube,
                        "Time deve ter três zagueiros.",
                        "3-5-2",
                        "O time deve ter três zagueiros",
                        "ESPECULADO")));
        FonteDados fonte = fonteRss(
                TipoDeFonte.OFICIAL,
                "/feed-oficial.xml",
                item("o-1", "Boletim", "O lateral cumpre suspensão. O time deve ter três zagueiros."));

        coletarEsperandoTextos(fonte, 1);
        extrator.extrairDoClube(clube.id());

        List<Map<String, Object>> fatos = cenario.noClube(
                clube.id(),
                () -> jdbc.queryForList(
                        "SELECT tipo, confianca FROM fato_verificado WHERE fonte_id = ? ORDER BY tipo", fonte.id()));
        assertThat(fatos)
                .containsExactly(
                        Map.of("tipo", "PROVAVEL_ESCALACAO", "confianca", "RUMOR"),
                        Map.of("tipo", "SUSPENSAO", "confianca", "OFICIAL"));
    }

    @Test
    void nome_ambiguo_vai_para_a_revisao_e_nao_liga_por_palpite() {
        cenario.novoAtleta(clube.id(), "Diego Rocha", Posicao.ZAGUEIRO);
        cenario.novoAtleta(clube.id(), "Diego Lima", Posicao.CENTROAVANTE);
        ia.extrairCom(p -> fatos(new FatoExtraido(
                "LESAO", "Diego", nomeDoClube, "Diego é dúvida.", null, "Diego é dúvida", "ESPECULADO")));
        FonteDados fonte = fonteRss(TipoDeFonte.IMPRENSA, "/feed-ambiguo.xml", item("d-1", "Diego é dúvida", ""));

        coletarEsperandoTextos(fonte, 1);
        extrator.extrairDoClube(clube.id());

        Map<String, Object> fato = unico("SELECT * FROM fato_verificado WHERE fonte_id = ?", fonte.id());
        assertThat(fato.get("entidade_id")).isNull();
        Map<String, Object> pendente =
                unico("SELECT * FROM equivalencia_externa WHERE fonte_id = ? AND tipo = 'ATLETA'", fonte.id());
        assertThat(pendente.get("situacao")).isEqualTo("PENDENTE");
        assertThat(pendente.get("nome_na_fonte")).isEqualTo("Diego");
        assertThat(pendente.get("id_externo")).isEqualTo("texto:diego");
    }

    @Test
    void atleta_de_outro_time_nao_e_comparado_com_o_elenco() {
        cenario.novoAtleta(clube.id(), "Ruan Costa", Posicao.CENTROAVANTE);
        String adversario = cenario.novoTime().nome();
        ia.extrairCom(p -> fatos(new FatoExtraido(
                "LESAO", "Ruan Costa", adversario, "Ruan Costa está fora.", null, "Ruan Costa está fora", "AFIRMADO")));
        FonteDados fonte =
                fonteRss(TipoDeFonte.IMPRENSA, "/feed-adversario.xml", item("r-1", "Ruan Costa está fora", ""));

        coletarEsperandoTextos(fonte, 1);
        extrator.extrairDoClube(clube.id());

        Map<String, Object> fato = unico(
                "SELECT entidade_id, cardinality(times) AS times FROM fato_verificado" + " WHERE fonte_id = ?",
                fonte.id());
        assertThat(fato.get("entidade_id")).isNull();
        assertThat(fato.get("times")).isEqualTo(1);
        assertThat(contar(
                        "SELECT count(*) FROM equivalencia_externa WHERE fonte_id = ? AND tipo = 'ATLETA'", fonte.id()))
                .isZero();
    }

    @Test
    void texto_sem_fato_fica_registrado_e_item_repetido_nao_e_extraido_de_novo() {
        FonteDados fonte = fonteRss(
                TipoDeFonte.IMPRENSA,
                "/feed-repetido.xml",
                item("x-1", "Clube anuncia novo patrocinador", "Contrato de três anos."));

        coletarEsperandoTextos(fonte, 1);
        extrator.extrairDoClube(clube.id());
        // A segunda coleta traz o mesmo item.
        coletarEsperandoTextos(fonte, 1);
        extrator.extrairDoClube(clube.id());

        assertThat(ia.pedidos()).hasSize(1);
        assertThat(unico("SELECT situacao FROM texto_coletado WHERE fonte_id = ?", fonte.id())
                        .get("situacao"))
                .isEqualTo("SEM_FATO");
        assertThat(contar("SELECT count(*) FROM fato_verificado WHERE fonte_id = ?", fonte.id()))
                .isZero();
    }

    @Test
    void ia_fora_do_ar_adia_e_resposta_rejeitada_falha_sem_perder_o_resto() {
        FonteDados fonte = fonteRss(
                TipoDeFonte.IMPRENSA,
                "/feed-falhas.xml",
                item("f-1", "Primeira", "Texto um."),
                item("f-2", "Segunda", "Texto dois."));
        coletarEsperandoTextos(fonte, 2);

        ia.extrairCom(p -> {
            throw new IaIndisponivelException("fora do ar");
        });
        ExtratorDeFatos.Resumo adiado = extrator.extrairDoClube(clube.id());
        assertThat(adiado.adiados()).isEqualTo(2);
        assertThat(contar(
                        "SELECT count(*) FROM texto_coletado WHERE fonte_id = ? AND situacao = 'PENDENTE'"
                                + " AND texto IS NOT NULL",
                        fonte.id()))
                .isEqualTo(2);

        ia.extrairCom(p -> {
            if (p.texto().startsWith("Primeira")) {
                throw new RespostaDaIaRejeitadaException("trecho inventado");
            }
            return fatos();
        });
        ExtratorDeFatos.Resumo depois = extrator.extrairDoClube(clube.id());

        assertThat(depois.falhos()).isEqualTo(1);
        List<Map<String, Object>> textos = cenario.noClube(
                clube.id(),
                () -> jdbc.queryForList(
                        "SELECT titulo, situacao, tentativas, texto FROM texto_coletado WHERE fonte_id = ? ORDER BY titulo",
                        fonte.id()));
        assertThat(textos).extracting(t -> t.get("situacao")).containsExactly("FALHOU", "SEM_FATO");
        assertThat(textos).extracting(t -> t.get("tentativas")).containsExactly(2, 2);
        assertThat(textos).extracting(t -> t.get("texto")).containsOnlyNulls();
    }

    @Test
    void depois_de_tres_rodadas_sem_ia_o_texto_falha_e_e_apagado() {
        FonteDados fonte = fonteRss(TipoDeFonte.IMPRENSA, "/feed-sem-ia.xml", item("s-1", "Notícia", "Texto."));
        coletarEsperandoTextos(fonte, 1);
        ia.extrairCom(p -> {
            throw new IllegalStateException("token recusado");
        });

        extrator.extrairDoClube(clube.id());
        extrator.extrairDoClube(clube.id());
        ExtratorDeFatos.Resumo terceira = extrator.extrairDoClube(clube.id());

        assertThat(terceira.falhos()).isEqualTo(1);
        Map<String, Object> texto = unico("SELECT * FROM texto_coletado WHERE fonte_id = ?", fonte.id());
        assertThat(texto.get("situacao")).isEqualTo("FALHOU");
        assertThat(texto.get("texto")).isNull();
        assertThat((String) texto.get("erro")).contains("token recusado");
        assertThat(extrator.extrairDoClube(clube.id()).textos()).isZero();
    }

    @Test
    void textos_de_um_clube_nao_aparecem_para_outro() {
        FonteDados fonte = fonteRss(TipoDeFonte.IMPRENSA, "/feed-isolado.xml", item("i-1", "Notícia", "Texto."));
        coletarEsperandoTextos(fonte, 1);

        Clube outro = cenario.novoClube();
        Long vistos = cenario.noClube(
                outro.id(), () -> jdbc.queryForObject("SELECT count(*) FROM texto_coletado", Long.class));
        assertThat(vistos).isZero();
        assertThat(extrator.extrairDoClube(outro.id()).textos()).isZero();
    }

    private FonteDados fonteRss(TipoDeFonte tipo, String caminho, String... itens) {
        String unico = "/extracao/" + UUID.randomUUID() + caminho;
        FEEDS.responder(unico, 200, "application/rss+xml", """
                <?xml version="1.0" encoding="UTF-8"?>
                <rss version="2.0"><channel><title>Jornal</title><link>https://jornal.teste</link>
                %s
                </channel></rss>
                """.formatted(String.join("\n", itens)));
        return cenario.noClube(
                clube.id(),
                () -> fontes.salvar(new FonteDados(
                        UUID.randomUUID(),
                        clube.id(),
                        "Jornal " + caminho,
                        tipo,
                        FEEDS.url(unico),
                        "rss",
                        new BigDecimal("0.4"),
                        ModoDeUso.SO_ALERTAR,
                        true,
                        List.of(Duration.ofHours(24)))));
    }

    private static String item(String id, String titulo, String descricao) {
        return """
                <item><title>%s</title><link>https://jornal.teste/materia/%s</link><guid>%s</guid>
                <description><![CDATA[%s]]></description></item>
                """.formatted(titulo, id, id, descricao);
    }

    private void coletarEsperandoTextos(FonteDados fonte, int esperados) {
        UUID partida = cenario.novaPartida(
                        competicao,
                        1,
                        Instant.now().plus(Duration.ofHours(30)).truncatedTo(ChronoUnit.MINUTES),
                        clube.timeId(),
                        cenario.novoTime().id())
                .id();
        String processados =
                "SELECT count(*) FROM evento_processado WHERE consumidor = 'extracao-textos'" + " AND clube_id = ?";
        long antes = contar(processados, clube.id());
        UUID coleta = coletas.coletarAgora(clube.id(), fonte.id(), partida).id();
        Instant limite = Instant.now().plusSeconds(20);
        while (contar(processados, clube.id()) == antes) {
            if (Instant.now().isAfter(limite)) {
                throw new AssertionError("coleta " + coleta + " não foi processada pela extração");
            }
            dormir();
        }
        assertThat(contar("SELECT count(*) FROM texto_coletado WHERE fonte_id = ?", fonte.id()))
                .isEqualTo(esperados);
    }

    private static FatosExtraidos fatos(FatoExtraido... fatos) {
        return new FatosExtraidos(List.of(fatos), "simulado", "extrair-fatos@v2", 1);
    }

    private Map<String, Object> unico(String sql, Object... args) {
        List<Map<String, Object>> linhas = cenario.noClube(clube.id(), () -> jdbc.queryForList(sql, args));
        assertThat(linhas).hasSize(1);
        return linhas.getFirst();
    }

    private long contar(String sql, Object... args) {
        Long n = cenario.noClube(clube.id(), () -> jdbc.queryForObject(sql, Long.class, args));
        return n == null ? 0 : n;
    }

    private static void dormir() {
        try {
            Thread.sleep(50);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }
}
