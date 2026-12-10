package br.com.gestaofutebol.adversario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.adversario.aplicacao.RelatorioAutomaticoServico;
import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.PartidaEncerrada;
import br.com.gestaofutebol.calendario.dominio.Placar;
import br.com.gestaofutebol.calendario.dominio.SituacaoPartida;
import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.ia.dominio.FatosExtraidos;
import br.com.gestaofutebol.ia.dominio.FatosExtraidos.FatoExtraido;
import br.com.gestaofutebol.ia.dominio.IaIndisponivelException;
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
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * T026: do encerramento da partida à notificação, sozinho. Fontes RSS locais ({@link ServidorDeFeeds}),
 * IA programável e o agendador desligado: o teste chama {@link RelatorioAutomaticoServico#avancarDoClube}
 * no lugar dele.
 */
@TesteDeIntegracao
class RelatorioAutomaticoIT {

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
    IaProgramavel ia;

    @Autowired
    RelatorioAutomaticoServico automatico;

    @Autowired
    FilaDeEventos fila;

    private Clube clube;
    private Competicao competicao;
    private Time rival;
    private Time terceiro;
    private Partida jogoDeHoje;
    private Partida proxima;
    private Usuario comissao;
    private Usuario gestor;
    private Usuario analista;
    private Instant agora;

    @BeforeEach
    void preparar() throws Exception {
        clube = cenario.novoClube();
        competicao = cenario.novaCompeticao(clube.id());
        rival = cenario.novoTime();
        terceiro = cenario.novoTime();
        comissao = cenario.novoUsuario(clube.id(), Perfil.COMISSAO_TECNICA);
        gestor = cenario.novoUsuario(clube.id(), Perfil.GESTOR);
        analista = cenario.novoUsuario(clube.id(), Perfil.ANALISTA);
        agora = Instant.now().truncatedTo(ChronoUnit.MINUTES);
        // Histórico do rival (não é jogo do clube: não abre relatório).
        Partida doRival =
                cenario.novaPartida(competicao, 1, agora.minus(Duration.ofDays(9)), rival.id(), terceiro.id());
        cenario.resultado(doRival, SituacaoPartida.ENCERRADA, new Placar(2, 1));
        jogoDeHoje =
                cenario.novaPartida(competicao, 2, agora.minus(Duration.ofHours(3)), clube.timeId(), terceiro.id());
        proxima = cenario.novaPartida(competicao, 3, agora.plus(Duration.ofDays(5)), rival.id(), clube.timeId());

        // A IA devolve o que o título da matéria pede: "TIPO|atleta|valor".
        ia.extrairCom(p -> {
            String[] partes = p.texto().split("\n\n", 2);
            String[] titulo = partes[0].strip().split("\\|", -1);
            return new FatosExtraidos(
                    List.of(new FatoExtraido(
                            titulo[0],
                            titulo[1].isBlank() ? null : titulo[1],
                            rival.nome(),
                            partes[1].strip(),
                            titulo[2].isBlank() ? null : titulo[2],
                            partes[1].strip(),
                            "AFIRMADO")),
                    "simulado",
                    "extrair-fatos@v2",
                    1);
        });
    }

    @AfterEach
    void limpar() throws Exception {
        ia.limpar();
    }

    @Test
    void encerrar_a_partida_dispara_coleta_relatorio_e_notificacao_sozinho() throws Exception {
        FonteDados jornal = fonte("Jornal A");
        noFeed(jornal, "LESAO|Carlos Mendes|", "Carlos Mendes sentiu a coxa e desfalca o rival.");

        cenario.resultado(jogoDeHoje, SituacaoPartida.ENCERRADA, new Placar(1, 0));
        assertThat(execucoes()).containsExactly(Map.entry(0, "AGUARDANDO_JOGO"));

        cicloAte("CONCLUIDA");

        // Relatório publicado sobre o rival, com o fato da coleta disparada pelo ciclo.
        String relatorio = relatorioMaisNovo();
        assertThat(relatorio).isNotNull();
        String json = cenario.noClube(
                clube.id(),
                () -> jdbc.queryForObject(
                        "SELECT conteudo::text FROM relatorio_adversario WHERE id = ?::uuid", String.class, relatorio));
        assertThat(json).contains("Adversário: Carlos Mendes está lesionado.");
        assertThat(execucoes())
                .containsExactlyInAnyOrder(
                        Map.entry(0, "CONCLUIDA"),
                        Map.entry(48 * 60, "AGENDADA"),
                        Map.entry(24 * 60, "AGENDADA"),
                        Map.entry(2 * 60, "AGENDADA"));

        // "Relatório pronto" para a comissão e o gestor, com o link do relatório; não para o analista.
        fila.aguardarAlertas(clube.id());
        String link = "/calendario/partidas/" + proxima.id() + "/relatorio?versao=" + relatorio;
        for (Usuario u : List.of(comissao, gestor)) {
            notificacoes(u)
                    .andExpect(jsonPath("$.itens[0].tipo").value("RELATORIO_PRONTO"))
                    .andExpect(jsonPath("$.itens[0].titulo").value("Relatório do adversário pronto: " + rival.nome()))
                    .andExpect(jsonPath("$.itens[0].mensagem").value(containsString(rival.nome() + " x ")))
                    .andExpect(jsonPath("$.itens[0].mensagem").value(containsString("afirmaç")))
                    .andExpect(jsonPath("$.itens[0].link").value(link));
        }
        notificacoes(analista).andExpect(jsonPath("$.itens[*].tipo").value(not(hasItem("RELATORIO_PRONTO"))));
    }

    @Test
    void o_mesmo_encerramento_nunca_gera_dois_relatorios_e_temporada_importada_so_segue_a_ultima() throws Exception {
        fonte("Jornal A");
        noFeed(fonteAtiva(), "LESAO|Carlos Mendes|", "Carlos Mendes desfalca o rival.");
        // Uma partida anterior do clube encerrada junto (como numa importação de temporada).
        Partida anterior =
                cenario.novaPartida(competicao, 1, agora.minus(Duration.ofDays(4)), clube.timeId(), rival.id());
        cenario.resultado(anterior, SituacaoPartida.ENCERRADA, new Placar(0, 0));
        Partida encerrada = cenario.resultado(jogoDeHoje, SituacaoPartida.ENCERRADA, new Placar(1, 0));

        // O mesmo evento entregue de novo (duas vezes) não abre outro relatório.
        var evento = new PartidaEncerrada(
                encerrada.id(),
                clube.id(),
                competicao.id(),
                encerrada.mandanteId(),
                encerrada.visitanteId(),
                new Placar(1, 0),
                Instant.now());
        cenario.noClube(clube.id(), () -> {
            automatico.aoEncerrar(evento);
            automatico.aoEncerrar(evento);
            return null;
        });
        assertThat(execucoes())
                .containsExactlyInAnyOrder(Map.entry(0, "AGUARDANDO_JOGO"), Map.entry(0, "AGUARDANDO_JOGO"));

        cicloAte("CONCLUIDA");
        avancar();

        assertThat(execucaoDe(anterior.id())).isEqualTo("DESCARTADA");
        assertThat(execucaoDe(encerrada.id())).isEqualTo("CONCLUIDA");
        assertThat(cenario.noClube(
                        clube.id(),
                        () -> jdbc.queryForObject(
                                "SELECT count(*) FROM relatorio_adversario WHERE partida_id = ?",
                                Long.class,
                                proxima.id())))
                .isEqualTo(1);
    }

    @Test
    void revisao_antes_do_jogo_gera_nova_versao_e_avisa_o_que_mudou() throws Exception {
        FonteDados jornal = fonte("Jornal A");
        noFeed(jornal, "PROVAVEL_ESCALACAO||4-3-3", "O técnico deve manter o 4-3-3.");
        cenario.resultado(jogoDeHoje, SituacaoPartida.ENCERRADA, new Placar(1, 0));
        cicloAte("CONCLUIDA");
        fila.aguardarAlertas(clube.id());

        // Coleta agendada de outra fonte, antes do marco de 48 h: a escalação provável mudou.
        FonteDados portal = fonte("Portal B");
        noFeed(portal, "PROVAVEL_ESCALACAO||4-4-2", "Novidade: o técnico vai de 4-4-2.");
        coletas.coletarAgora(clube.id(), portal.id(), proxima.id());
        esperar(() -> textosDa(portal) > 0, "a coleta do Portal B chegou à extração");
        // O jogo foi antecipado para daqui a 47 h: o marco de 48 h (mais a espera) já passou.
        cenario.noClube(
                clube.id(),
                () -> jdbc.update(
                        "UPDATE partida SET data_hora = ? WHERE id = ?",
                        Timestamp.from(agora.plus(Duration.ofHours(47))),
                        proxima.id()));

        avancar();

        assertThat(execucoes()).contains(Map.entry(48 * 60, "CONCLUIDA"), Map.entry(24 * 60, "AGENDADA"));
        fila.aguardarAlertas(clube.id());
        notificacoes(comissao)
                .andExpect(jsonPath("$.itens[0].tipo").value("RELATORIO_ATUALIZADO"))
                .andExpect(jsonPath("$.itens[0].titulo").value("Relatório atualizado: " + rival.nome() + " (versão 2)"))
                .andExpect(jsonPath("$.itens[0].mensagem").value(containsString("O que mudou: Possíveis escalações")))
                .andExpect(jsonPath("$.itens[0].mensagem").value(containsString("4-4-2")))
                .andExpect(jsonPath("$.itens[1].tipo").value("RELATORIO_PRONTO"));
    }

    @Test
    void falha_na_coleta_de_uma_fonte_nao_impede_o_relatorio_com_as_demais() throws Exception {
        FonteDados fora = fonte("Fora do ar");
        FEEDS.responder(caminho(fora), 500, "text/plain", "erro");
        FonteDados jornal = fonte("Jornal A");
        noFeed(jornal, "LESAO|Carlos Mendes|", "Carlos Mendes desfalca o rival.");

        cenario.resultado(jogoDeHoje, SituacaoPartida.ENCERRADA, new Placar(1, 0));
        cicloAte("CONCLUIDA");

        String relatorio = relatorioMaisNovo();
        assertThat(cenario.noClube(
                        clube.id(),
                        () -> jdbc.queryForObject(
                                "SELECT conteudo::text FROM relatorio_adversario WHERE id = ?::uuid",
                                String.class,
                                relatorio)))
                .contains("Carlos Mendes");
    }

    @Test
    void sem_proximo_jogo_aguarda_avisa_o_analista_uma_vez_e_segue_quando_o_jogo_chega() throws Exception {
        // Remove o próximo jogo do calendário: o clube ainda não tem o jogo seguinte.
        cenario.noClube(clube.id(), () -> jdbc.update("DELETE FROM partida WHERE id = ?", proxima.id()));
        fonte("Jornal A");
        noFeed(fonteAtiva(), "LESAO|Carlos Mendes|", "Carlos Mendes desfalca o rival.");

        cenario.resultado(jogoDeHoje, SituacaoPartida.ENCERRADA, new Placar(1, 0));
        avancar();
        avancar();

        assertThat(execucoes()).containsExactly(Map.entry(0, "AGUARDANDO_JOGO"));
        fila.aguardarAlertas(clube.id());
        notificacoes(analista)
                .andExpect(jsonPath("$.totalItens").value(1))
                .andExpect(jsonPath("$.itens[0].tipo").value("RELATORIO_AUTOMATICO"))
                .andExpect(jsonPath("$.itens[0].titulo").value("Relatório automático aguardando o próximo jogo"));

        proxima = cenario.novaPartida(competicao, 3, agora.plus(Duration.ofDays(4)), rival.id(), clube.timeId());
        cicloAte("CONCLUIDA");
        assertThat(relatorioMaisNovo()).isNotNull();
    }

    @Test
    void ia_fora_do_ar_avisa_o_analista_e_tenta_de_novo_depois() throws Exception {
        noFeed(fonte("Jornal A"), "LESAO|Carlos Mendes|", "Carlos Mendes desfalca o rival.");
        ia.relatarCom(p -> {
            throw new IaIndisponivelException("fora do ar");
        });

        cenario.resultado(jogoDeHoje, SituacaoPartida.ENCERRADA, new Placar(1, 0));
        esperar(
                () -> {
                    avancar();
                    return tentativas() > 0;
                },
                "a geração falhou uma vez");

        assertThat(execucoes()).contains(Map.entry(0, "COLETANDO"));
        Map<String, Object> linha = cenario.noClube(
                clube.id(),
                () -> jdbc.queryForMap(
                        "SELECT ultimo_erro, proxima_tentativa_em FROM relatorio_automatico WHERE marco_min = 0"
                                + " AND partida_encerrada_id = ?",
                        jogoDeHoje.id()));
        assertThat(linha.get("ultimo_erro")).isEqualTo("o serviço de IA está indisponível");
        assertThat(((Timestamp) linha.get("proxima_tentativa_em")).toInstant()).isAfter(Instant.now());
        // Antes da hora da nova tentativa, a passada não mexe nela.
        avancar();
        assertThat(tentativas()).isEqualTo(1);

        fila.aguardarAlertas(clube.id());
        notificacoes(analista)
                .andExpect(jsonPath("$.itens[0].tipo").value("RELATORIO_AUTOMATICO"))
                .andExpect(jsonPath("$.itens[0].titulo").value("Relatório automático com falha"))
                .andExpect(jsonPath("$.itens[0].mensagem").value(containsString("o serviço de IA está indisponível")));
        notificacoes(comissao).andExpect(jsonPath("$.totalItens").value(0));
    }

    // --- apoio ------------------------------------------------------------------------------------------

    private void avancar() {
        automatico.avancarDoClube(clube.id());
    }

    /** Leva o relatório inicial adiante até a situação, como o agendador faria a cada passada. */
    private void cicloAte(String situacao) {
        esperar(
                () -> {
                    avancar();
                    return situacao.equals(execucaoDe(jogoDeHoje.id()));
                },
                "o relatório inicial chegou a " + situacao);
    }

    private static void esperar(Supplier<Boolean> condicao, String oQue) {
        Instant limite = Instant.now().plusSeconds(30);
        while (!condicao.get()) {
            if (Instant.now().isAfter(limite)) {
                throw new AssertionError("não aconteceu a tempo: " + oQue);
            }
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AssertionError(e);
            }
        }
    }

    /** (marco em minutos, situação) de cada execução do clube. */
    private List<Map.Entry<Integer, String>> execucoes() {
        return cenario.noClube(
                clube.id(),
                () -> jdbc.query(
                        "SELECT marco_min, situacao FROM relatorio_automatico WHERE clube_id = ? ORDER BY criada_em,"
                                + " marco_min DESC",
                        (rs, i) -> Map.entry(rs.getInt(1), rs.getString(2)),
                        clube.id()));
    }

    private String execucaoDe(UUID encerrada) {
        return cenario.noClube(
                clube.id(),
                () -> jdbc
                        .query(
                                "SELECT situacao FROM relatorio_automatico WHERE partida_encerrada_id = ? AND"
                                        + " marco_min = 0",
                                (rs, i) -> rs.getString(1),
                                encerrada)
                        .stream()
                        .findFirst()
                        .orElse(null));
    }

    private int tentativas() {
        return cenario.noClube(
                clube.id(),
                () -> jdbc.queryForObject(
                        "SELECT tentativas FROM relatorio_automatico WHERE marco_min = 0 AND partida_encerrada_id = ?",
                        Integer.class,
                        jogoDeHoje.id()));
    }

    private String relatorioMaisNovo() {
        return cenario.noClube(
                clube.id(),
                () -> jdbc
                        .query(
                                "SELECT id::text FROM relatorio_adversario WHERE partida_id = ? ORDER BY versao DESC",
                                (rs, i) -> rs.getString(1),
                                proxima.id())
                        .stream()
                        .findFirst()
                        .orElse(null));
    }

    private org.springframework.test.web.servlet.ResultActions notificacoes(Usuario u) {
        try {
            return mvc.perform(get("/api/v1/notificacoes").header("Authorization", Autenticacao.bearer(mvc, u)))
                    .andExpect(status().isOk());
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    private FonteDados fonte(String nome) {
        return cenario.noClube(
                clube.id(),
                () -> fontes.salvar(new FonteDados(
                        UUID.randomUUID(),
                        clube.id(),
                        nome,
                        TipoDeFonte.IMPRENSA,
                        FEEDS.url("/automatico/" + UUID.randomUUID() + ".xml"),
                        "rss",
                        new BigDecimal("0.40"),
                        ModoDeUso.SO_ALERTAR,
                        true,
                        List.of(Duration.ofHours(24)))));
    }

    private FonteDados fonteAtiva() {
        return cenario.noClube(clube.id(), () -> fontes.ativas(clube.id()).getFirst());
    }

    private static String caminho(FonteDados fonte) {
        return fonte.url().substring(fonte.url().indexOf("/automatico/"));
    }

    /** Uma matéria nova no feed da fonte (substitui a anterior). */
    private static void noFeed(FonteDados fonte, String titulo, String trecho) {
        FEEDS.responder(caminho(fonte), 200, "application/rss+xml", """
                <?xml version="1.0" encoding="UTF-8"?>
                <rss version="2.0"><channel><title>%s</title>
                <item><title>%s</title><link>https://jornal.teste/materia/%s</link><description>%s</description></item>
                </channel></rss>
                """.formatted(
                        fonte.nome(), titulo, UUID.randomUUID(), trecho));
    }

    private long textosDa(FonteDados fonte) {
        return cenario.noClube(
                clube.id(),
                () -> jdbc.queryForObject(
                        "SELECT count(*) FROM texto_coletado WHERE fonte_id = ?", Long.class, fonte.id()));
    }
}
