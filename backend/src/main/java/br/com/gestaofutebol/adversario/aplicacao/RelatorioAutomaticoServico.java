package br.com.gestaofutebol.adversario.aplicacao;

import br.com.gestaofutebol.adversario.dominio.ExecucaoAutomatica;
import br.com.gestaofutebol.adversario.dominio.ExecucaoAutomatica.SituacaoDaExecucao;
import br.com.gestaofutebol.adversario.dominio.ExecucoesAutomaticas;
import br.com.gestaofutebol.adversario.dominio.MudancasNoRelatorio;
import br.com.gestaofutebol.adversario.dominio.ProximoConfronto;
import br.com.gestaofutebol.adversario.dominio.RelatorioAutomaticoPendente;
import br.com.gestaofutebol.adversario.dominio.RelatorioAutomaticoPublicado;
import br.com.gestaofutebol.adversario.dominio.RelatorioGerado;
import br.com.gestaofutebol.adversario.dominio.RelatoriosDoAdversario;
import br.com.gestaofutebol.adversario.dominio.ResumoDoRelatorio;
import br.com.gestaofutebol.adversario.dominio.Revisoes;
import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.Competicoes;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.PartidaEncerrada;
import br.com.gestaofutebol.calendario.dominio.Partidas;
import br.com.gestaofutebol.calendario.dominio.SituacaoPartida;
import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.clube.dominio.Clubes;
import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.clube.dominio.Times;
import br.com.gestaofutebol.compartilhado.aplicacao.Calendario;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.PublicadorDeEventos;
import br.com.gestaofutebol.extracao.aplicacao.ExtratorDeFatos;
import br.com.gestaofutebol.ia.dominio.IaIndisponivelException;
import br.com.gestaofutebol.ia.dominio.RespostaDaIaRejeitadaException;
import br.com.gestaofutebol.ingestao.aplicacao.ColetaServico;
import br.com.gestaofutebol.ingestao.aplicacao.DistribuidorDeColetas;
import br.com.gestaofutebol.ingestao.dominio.ColetaBruta;
import br.com.gestaofutebol.ingestao.dominio.ColetasBrutas;
import br.com.gestaofutebol.ingestao.dominio.FonteDados;
import br.com.gestaofutebol.ingestao.dominio.FontesDeDados;
import br.com.gestaofutebol.ingestao.dominio.StatusDaColeta;
import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Relatório automático depois de cada jogo (T026, docs/04-ia-adversario.md).
 *
 * <ol>
 *   <li>O encerramento de uma partida do clube abre o relatório inicial na mesma transação (o mesmo
 *       encerramento nunca abre dois).
 *   <li>O agendador acha o próximo jogo ({@link ProximoConfronto}); sem jogo, espera e avisa o analista
 *       uma vez.
 *   <li>Dispara uma coleta em cada fonte ativa e espera elas terminarem e serem processadas (ou o tempo
 *       {@code espera-da-coleta}). Fonte que falha não segura as outras.
 *   <li>Extrai os textos pendentes, gera o relatório (T025) e publica "relatório pronto" para a comissão
 *       técnica e o gestor, na transação que grava o relatório.
 *   <li>Nas revisões (48 h, 24 h e 2 h antes, depois da coleta agendada de cada marco) gera a versão
 *       seguinte e avisa o que mudou.
 * </ol>
 *
 * <p>Falha numa etapa avisa o analista e tenta de novo até {@code tentativas}; não segura as outras
 * execuções. O LLM é chamado fora de transação; o texto dele nunca vai para log nem para o aviso.
 */
@Service
public class RelatorioAutomaticoServico {

    private static final Logger log = LoggerFactory.getLogger(RelatorioAutomaticoServico.class);
    private static final DateTimeFormatter QUANDO =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(Calendario.FUSO);

    static final String SEM_PROXIMO_JOGO = "SEM_PROXIMO_JOGO";
    static final String JOGO_JA_COBERTO = "o próximo jogo já tem relatório automático de outro encerramento";
    static final String JOGO_COMECOU = "o jogo já começou ou não está mais agendado";

    private final ExecucoesAutomaticas execucoes;
    private final Partidas partidas;
    private final Competicoes competicoes;
    private final Clubes clubes;
    private final Times times;
    private final FontesDeDados fontes;
    private final ColetaServico coleta;
    private final ColetasBrutas coletas;
    private final DistribuidorDeColetas distribuidor;
    private final ExtratorDeFatos extrator;
    private final RelatorioDoAdversarioServico geracao;
    private final RelatoriosDoAdversario relatorios;
    private final PublicadorDeEventos eventos;
    private final ContextoDeClube contexto;
    private final TransactionTemplate transacao;
    private final PropriedadesDoAdversario.Automatico propriedades;
    private final Clock relogio;

    public RelatorioAutomaticoServico(
            ExecucoesAutomaticas execucoes,
            Partidas partidas,
            Competicoes competicoes,
            Clubes clubes,
            Times times,
            FontesDeDados fontes,
            ColetaServico coleta,
            ColetasBrutas coletas,
            DistribuidorDeColetas distribuidor,
            ExtratorDeFatos extrator,
            RelatorioDoAdversarioServico geracao,
            RelatoriosDoAdversario relatorios,
            PublicadorDeEventos eventos,
            ContextoDeClube contexto,
            PlatformTransactionManager transacoes,
            PropriedadesDoAdversario propriedades,
            Clock relogio) {
        this.execucoes = execucoes;
        this.partidas = partidas;
        this.competicoes = competicoes;
        this.clubes = clubes;
        this.times = times;
        this.fontes = fontes;
        this.coleta = coleta;
        this.coletas = coletas;
        this.distribuidor = distribuidor;
        this.extrator = extrator;
        this.geracao = geracao;
        this.relatorios = relatorios;
        this.eventos = eventos;
        this.contexto = contexto;
        this.transacao = new TransactionTemplate(transacoes);
        this.transacao.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.propriedades = propriedades.automatico();
        this.relogio = relogio;
    }

    /**
     * Na transação do encerramento: abre o relatório inicial se o clube jogou a partida. Só grava uma
     * linha; o trabalho é do agendador.
     */
    @EventListener
    public void aoEncerrar(PartidaEncerrada e) {
        Optional<Clube> clube = clubes.porId(e.clubeId());
        if (clube.isEmpty()) {
            return;
        }
        UUID time = clube.get().timeId();
        if (!time.equals(e.mandanteId()) && !time.equals(e.visitanteId())) {
            return;
        }
        execucoes.abrirInicial(e.clubeId(), e.partidaId(), agora());
    }

    /** Uma passada em todos os clubes com execução aberta. Chamado pelo agendador. */
    public int avancarTodos() {
        int total = 0;
        for (UUID clubeId : execucoes.clubesComAbertas()) {
            try {
                total += avancarDoClube(clubeId);
            } catch (RuntimeException e) {
                log.error("Relatório automático do clube {} falhou", clubeId, e);
            }
        }
        return total;
    }

    /** @return quantas execuções abertas do clube foram examinadas nesta passada */
    public int avancarDoClube(UUID clubeId) {
        List<ExecucaoAutomatica> lote = contexto.executarComo(
                clubeId,
                () -> transacao.execute(
                        s -> execucoes.abertasParaAvancar(clubeId, agora(), propriedades.execucoesPorPassada())));
        if (lote == null) {
            return 0;
        }
        for (ExecucaoAutomatica e : lote) {
            try {
                contexto.executarComo(clubeId, () -> {
                    avancar(e);
                    return null;
                });
            } catch (RuntimeException ex) {
                contexto.executarComo(clubeId, () -> {
                    falhou(e, ex);
                    return null;
                });
            }
        }
        return lote.size();
    }

    private void avancar(ExecucaoAutomatica e) {
        switch (e.situacao()) {
            case AGUARDANDO_JOGO -> prepararInicial(e);
            case AGENDADA -> revisar(e);
            case COLETANDO -> esperarColetas(e);
            default -> soltar(e);
        }
    }

    // --- relatório inicial ----------------------------------------------------------------------------

    private void prepararInicial(ExecucaoAutomatica e) {
        UUID clubeId = e.clubeId();
        ProximoConfronto.Decisao decisao = transacao.execute(s -> decidir(e));
        switch (decisao) {
            case ProximoConfronto.Descartar d -> gravar(descartada(e, d.motivo()));
            case ProximoConfronto.Aguardar a -> aguardarJogo(e);
            case ProximoConfronto.Preparar p -> {
                Partida proxima = p.proxima();
                Boolean coberto = transacao.execute(s -> execucoes.jogoJaCoberto(clubeId, proxima.id(), e.id()));
                if (Boolean.TRUE.equals(coberto)) {
                    gravar(descartada(e, JOGO_JA_COBERTO));
                    return;
                }
                List<UUID> disparadas = dispararColetas(clubeId, proxima.id());
                Instant agora = agora();
                transacao.executeWithoutResult(s -> {
                    for (var marco : Revisoes.agendaveis(proxima.dataHora(), propriedades.revisoes(), agora)) {
                        execucoes.agendarRevisao(clubeId, e.partidaEncerradaId(), proxima.id(), marco, agora);
                    }
                    execucoes.atualizar(
                            new ExecucaoAutomatica(
                                    e.id(),
                                    clubeId,
                                    e.partidaEncerradaId(),
                                    proxima.id(),
                                    null,
                                    SituacaoDaExecucao.COLETANDO,
                                    disparadas,
                                    agora,
                                    null,
                                    e.tentativas(),
                                    e.ultimoErro(),
                                    null,
                                    e.avisouSemJogo(),
                                    e.criadaEm()),
                            agora);
                });
            }
        }
    }

    private ProximoConfronto.Decisao decidir(ExecucaoAutomatica e) {
        UUID clubeId = e.clubeId();
        Optional<Partida> encerrada = partidas.porId(clubeId, e.partidaEncerradaId());
        Optional<Clube> clube = clubes.porId(clubeId);
        if (encerrada.isEmpty() || clube.isEmpty()) {
            return new ProximoConfronto.Descartar("a partida encerrada não existe mais");
        }
        List<UUID> doClube =
                competicoes.doClube(clubeId).stream().map(Competicao::id).toList();
        List<Partida> doTime = partidas.doTime(clubeId, clube.get().timeId(), doClube);
        return ProximoConfronto.decidir(encerrada.get(), doTime, agora());
    }

    private void aguardarJogo(ExecucaoAutomatica e) {
        transacao.executeWithoutResult(s -> {
            if (!e.avisouSemJogo()) {
                String partida = partidas.porId(e.clubeId(), e.partidaEncerradaId())
                        .map(p -> descricao(e.clubeId(), p))
                        .orElse("a partida encerrada");
                pendencia(
                        e,
                        SEM_PROXIMO_JOGO,
                        "Relatório automático aguardando o próximo jogo",
                        "Depois de " + partida + " não há próximo jogo do clube no calendário. O relatório do"
                                + " adversário sai sozinho assim que o jogo for cadastrado ou importado.");
            }
            execucoes.atualizar(
                    new ExecucaoAutomatica(
                            e.id(),
                            e.clubeId(),
                            e.partidaEncerradaId(),
                            null,
                            null,
                            SituacaoDaExecucao.AGUARDANDO_JOGO,
                            List.of(),
                            null,
                            null,
                            e.tentativas(),
                            e.ultimoErro(),
                            null,
                            true,
                            e.criadaEm()),
                    agora());
        });
    }

    /** Uma coleta em cada fonte ativa. Fonte que recusa (coleta recente, erro) fica de fora. */
    private List<UUID> dispararColetas(UUID clubeId, UUID partidaId) {
        List<FonteDados> ativas = transacao.execute(s -> fontes.ativas(clubeId));
        List<UUID> disparadas = new ArrayList<>();
        for (FonteDados fonte : ativas == null ? List.<FonteDados>of() : ativas) {
            try {
                disparadas.add(
                        coleta.coletarAgora(clubeId, fonte.id(), partidaId).id());
            } catch (RuntimeException ex) {
                log.warn(
                        "Relatório automático: coleta da fonte {} não disparou ({})",
                        fonte.id(),
                        ex.getClass().getSimpleName());
            }
        }
        return disparadas;
    }

    private void esperarColetas(ExecucaoAutomatica e) {
        Optional<Partida> jogo = transacao.execute(s -> partidas.porId(e.clubeId(), e.partidaId()));
        if (jogo == null || jogo.isEmpty() || comecou(jogo.get())) {
            gravar(descartada(e, JOGO_COMECOU));
            return;
        }
        boolean esgotou = e.coletaIniciadaEm() == null
                || !agora().isBefore(e.coletaIniciadaEm().plus(propriedades.esperaDaColeta()));
        if (!esgotou && !e.coletas().stream().allMatch(id -> terminada(e.clubeId(), id))) {
            soltar(e);
            return;
        }
        gerar(e, jogo.get());
    }

    /** A coleta acabou e, se deu certo, todos os processadores (importação, textos) já a viram. */
    private boolean terminada(UUID clubeId, UUID coletaId) {
        Optional<ColetaBruta> c = transacao.execute(s -> coletas.porId(clubeId, coletaId));
        if (c == null || c.isEmpty() || c.get().status() == StatusDaColeta.FALHOU) {
            return true;
        }
        return c.get().status() == StatusDaColeta.CONCLUIDA && distribuidor.processada(clubeId, coletaId);
    }

    // --- revisões ---------------------------------------------------------------------------------------

    private void revisar(ExecucaoAutomatica e) {
        Optional<Partida> jogo = transacao.execute(s -> partidas.porId(e.clubeId(), e.partidaId()));
        if (jogo == null || jogo.isEmpty() || comecou(jogo.get())) {
            gravar(descartada(e, JOGO_COMECOU));
            return;
        }
        Instant quando = Revisoes.quando(jogo.get().dataHora(), e.marco(), propriedades.esperaDaRevisao());
        if (agora().isBefore(quando)) {
            soltar(e);
            return;
        }
        gerar(e, jogo.get());
    }

    // --- geração e aviso --------------------------------------------------------------------------------

    private void gerar(ExecucaoAutomatica e, Partida jogo) {
        UUID clubeId = e.clubeId();
        for (int i = 0; i < propriedades.lotesDeExtracao(); i++) {
            if (extrator.extrairDoClube(clubeId).textos() == 0) {
                break;
            }
        }
        geracao.gerarSemChecarPerfil(jogo.id(), null, gravado -> publicado(e, jogo, gravado));
    }

    /** Na transação que grava o relatório: conclui a execução e publica o aviso. */
    private void publicado(ExecucaoAutomatica e, Partida jogo, RelatorioGerado gravado) {
        Instant agora = agora();
        execucoes.atualizar(
                new ExecucaoAutomatica(
                        e.id(),
                        e.clubeId(),
                        e.partidaEncerradaId(),
                        jogo.id(),
                        e.marco(),
                        SituacaoDaExecucao.CONCLUIDA,
                        e.coletas(),
                        e.coletaIniciadaEm(),
                        gravado.id(),
                        e.tentativas(),
                        e.ultimoErro(),
                        null,
                        e.avisouSemJogo(),
                        e.criadaEm()),
                agora);
        Optional<RelatorioGerado> anterior =
                e.inicial() ? Optional.empty() : relatorios.anterior(e.clubeId(), jogo.id(), gravado.versao());
        List<String> mudancas = anterior.map(a -> MudancasNoRelatorio.entre(a.relatorio(), gravado.relatorio()))
                .orElse(List.of());
        boolean inicial = e.inicial() || anterior.isEmpty();
        if (!inicial && mudancas.isEmpty()) {
            // Revisão sem mudança: a versão fica no histórico, sem aviso (decisão em aberto, docs/04).
            return;
        }
        eventos.publicar(new RelatorioAutomaticoPublicado(
                UUID.randomUUID(),
                e.clubeId(),
                gravado.id(),
                jogo.id(),
                gravado.versao(),
                inicial,
                gravado.relatorio().adversarioNome(),
                descricao(e.clubeId(), jogo),
                ResumoDoRelatorio.de(gravado.relatorio()),
                mudancas,
                agora));
    }

    private void falhou(ExecucaoAutomatica e, RuntimeException ex) {
        String erro = motivo(ex);
        log.warn("Relatório automático {} falhou: {}", e.id(), erro);
        int tentativas = e.tentativas() + 1;
        boolean desistiu = tentativas >= propriedades.tentativas();
        Instant agora = agora();
        transacao.executeWithoutResult(s -> {
            String partida = Optional.ofNullable(e.partidaId())
                    .flatMap(id -> partidas.porId(e.clubeId(), id))
                    .map(p -> descricao(e.clubeId(), p))
                    .orElse("o próximo jogo");
            String etapa = e.inicial() ? "INICIAL" : Revisoes.rotulo(e.marco()).replace(" ", "");
            String qual = e.inicial() ? "O relatório automático" : "A revisão de " + Revisoes.rotulo(e.marco());
            if (tentativas == 1) {
                pendencia(
                        e,
                        "FALHA_" + etapa,
                        "Relatório automático com falha",
                        qual + " de " + partida + " não saiu: " + erro + ". O sistema tenta de novo sozinho (até "
                                + propriedades.tentativas() + " tentativas).");
            }
            if (desistiu) {
                pendencia(
                        e,
                        "DESISTIU_" + etapa,
                        "Relatório automático parado",
                        qual + " de " + partida + " não saiu depois de " + tentativas + " tentativas (" + erro
                                + "). Gere o relatório pela tela do adversário.");
            }
            execucoes.atualizar(
                    new ExecucaoAutomatica(
                            e.id(),
                            e.clubeId(),
                            e.partidaEncerradaId(),
                            e.partidaId(),
                            e.marco(),
                            desistiu ? SituacaoDaExecucao.FALHOU : e.situacao(),
                            e.coletas(),
                            e.coletaIniciadaEm(),
                            e.relatorioId(),
                            tentativas,
                            erro,
                            desistiu ? null : agora.plus(propriedades.esperaEntreTentativas()),
                            e.avisouSemJogo(),
                            e.criadaEm()),
                    agora);
        });
    }

    /** Motivo para o analista: do sistema, nunca a mensagem crua (que pode trazer texto de fora). */
    static String motivo(RuntimeException ex) {
        return switch (ex) {
            case RespostaDaIaRejeitadaException r -> "o texto da IA não passou na validação";
            case IaIndisponivelException i -> "o serviço de IA está indisponível";
            default -> "erro inesperado (" + ex.getClass().getSimpleName() + ")";
        };
    }

    private void pendencia(ExecucaoAutomatica e, String motivo, String titulo, String mensagem) {
        eventos.publicar(new RelatorioAutomaticoPendente(
                UUID.randomUUID(), e.clubeId(), e.cicloId(), motivo, titulo, mensagem, agora()));
    }

    // --- apoio ------------------------------------------------------------------------------------------

    private boolean comecou(Partida p) {
        return p.situacao() != SituacaoPartida.AGENDADA || !p.dataHora().isAfter(agora());
    }

    private ExecucaoAutomatica descartada(ExecucaoAutomatica e, String motivo) {
        return new ExecucaoAutomatica(
                e.id(),
                e.clubeId(),
                e.partidaEncerradaId(),
                e.partidaId(),
                e.marco(),
                SituacaoDaExecucao.DESCARTADA,
                e.coletas(),
                e.coletaIniciadaEm(),
                e.relatorioId(),
                e.tentativas(),
                motivo,
                null,
                e.avisouSemJogo(),
                e.criadaEm());
    }

    private void gravar(ExecucaoAutomatica e) {
        transacao.executeWithoutResult(s -> execucoes.atualizar(e, agora()));
    }

    /** Sem mudança: só solta a trava para a próxima passada. */
    private void soltar(ExecucaoAutomatica e) {
        gravar(e);
    }

    /** "Mandante x Visitante · dd/MM/yyyy HH:mm". */
    private String descricao(UUID clubeId, Partida p) {
        Map<UUID, String> nomes = times.porIds(List.of(p.mandanteId(), p.visitanteId())).stream()
                .collect(Collectors.toMap(Time::id, Time::nome, (a, b) -> a));
        return nomes.getOrDefault(p.mandanteId(), "?") + " x " + nomes.getOrDefault(p.visitanteId(), "?") + " · "
                + QUANDO.format(p.dataHora());
    }

    private Instant agora() {
        return Instant.now(relogio);
    }
}
