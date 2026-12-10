package br.com.gestaofutebol.ingestao.aplicacao;

import br.com.gestaofutebol.compartilhado.aplicacao.ConflitoException;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import br.com.gestaofutebol.ingestao.dominio.ColetaBruta;
import br.com.gestaofutebol.ingestao.dominio.ColetasBrutas;
import br.com.gestaofutebol.ingestao.dominio.ConectorDeFonte;
import br.com.gestaofutebol.ingestao.dominio.ContextoDeColeta;
import br.com.gestaofutebol.ingestao.dominio.EventoDeColeta;
import br.com.gestaofutebol.ingestao.dominio.FonteDados;
import br.com.gestaofutebol.ingestao.dominio.FontesDeDados;
import br.com.gestaofutebol.ingestao.dominio.JanelaDeColeta;
import br.com.gestaofutebol.ingestao.dominio.LimiteDeRequisicoes;
import br.com.gestaofutebol.ingestao.dominio.PartidaParaColeta;
import br.com.gestaofutebol.ingestao.dominio.PartidasParaColetas;
import br.com.gestaofutebol.ingestao.dominio.PlanoDeColetas;
import br.com.gestaofutebol.ingestao.dominio.PublicadorDeColetas;
import br.com.gestaofutebol.ingestao.dominio.StatusDaColeta;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Um ciclo de coleta: para cada clube com fonte ativa, reserva as janelas devidas (cada uma roda uma
 * vez só, mesmo com várias instâncias), chama os conectores em paralelo, grava o dado bruto e
 * publica {@code ColetaConcluida} ou {@code ColetaFalhou}. A chamada ao conector fica fora de
 * transação. Falha de uma fonte não afeta as outras.
 *
 * <p>Saída de eventos por caixa de saída: a coleta gravada sem {@code evento_publicado_em} é
 * republicada no ciclo seguinte, então o evento sai pelo menos uma vez mesmo com o broker fora.
 *
 * <p>Observabilidade (T019): cada coleta loga com o identificador de correlação {@code coleta-<id>} e
 * alimenta as métricas {@code gf.ingestao.coleta} (tempo e resultado) e {@code gf.ingestao.coleta.bytes}
 * (volume), por conector.
 */
@Service
public class ColetaServico implements DisposableBean {

    private static final Logger LOG = LoggerFactory.getLogger(ColetaServico.class);

    private final FontesDeDados fontes;
    private final ColetasBrutas coletas;
    private final PartidasParaColetas partidas;
    private final ConectoresInstalados conectores;
    private final PublicadorDeColetas publicador;
    private final ContextoDeClube contexto;
    private final TransactionTemplate transacao;
    private final JdbcTemplate jdbc;
    private final Clock relogio;
    private final PropriedadesDaIngestao propriedades;
    private final ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor();
    private final ExecutorDeConector executor;
    private final MeterRegistry metricas;

    public ColetaServico(
            FontesDeDados fontes,
            ColetasBrutas coletas,
            PartidasParaColetas partidas,
            ConectoresInstalados conectores,
            PublicadorDeColetas publicador,
            ContextoDeClube contexto,
            PlatformTransactionManager transacoes,
            JdbcTemplate jdbc,
            Clock relogio,
            PropriedadesDaIngestao propriedades,
            ExecutorDeConector.Espera espera,
            MeterRegistry metricas) {
        this.fontes = fontes;
        this.coletas = coletas;
        this.partidas = partidas;
        this.conectores = conectores;
        this.publicador = publicador;
        this.contexto = contexto;
        this.transacao = new TransactionTemplate(transacoes);
        this.transacao.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.jdbc = jdbc;
        this.relogio = relogio;
        this.propriedades = propriedades;
        this.metricas = metricas;
        Map<String, LimiteDeRequisicoes> limites = new ConcurrentHashMap<>();
        this.executor = new ExecutorDeConector(
                propriedades.novaTentativa().politica(),
                propriedades.timeout(),
                codigo -> limites.computeIfAbsent(
                        codigo, c -> propriedades.limiteDo(c).criar()),
                relogio,
                espera,
                threads);
    }

    /** Coletas devidas de todos os clubes e eventos pendentes. Chamado pelo agendador. */
    public void executarCiclo() {
        Instant agora = Instant.now(relogio);
        for (UUID clubeId : jdbc.queryForList("SELECT * FROM ingestao_clubes_com_fontes_ativas()", UUID.class)) {
            try {
                coletarDevidas(clubeId);
            } catch (RuntimeException e) {
                LOG.error("Ciclo de coleta do clube {} falhou", clubeId, e);
            }
        }
        List<UUID> comPendencia = jdbc.queryForList(
                "SELECT * FROM ingestao_clubes_com_evento_pendente(?)",
                UUID.class,
                Timestamp.from(agora.minus(propriedades.republicarApos())));
        for (UUID clubeId : comPendencia) {
            republicarPendentes(clubeId);
        }
    }

    /** @return as coletas executadas neste ciclo (concluídas e falhas) */
    public List<ColetaBruta> coletarDevidas(UUID clubeId) {
        List<Tarefa> tarefas = contexto.executarComo(clubeId, () -> transacao.execute(s -> reservar(clubeId)));
        if (tarefas == null || tarefas.isEmpty()) {
            return List.of();
        }
        Semaphore vagas = new Semaphore(propriedades.coletasSimultaneas());
        List<Future<ColetaBruta>> emExecucao = new ArrayList<>();
        for (Tarefa tarefa : tarefas) {
            emExecucao.add(threads.submit(() -> {
                vagas.acquire();
                try {
                    return executar(tarefa);
                } finally {
                    vagas.release();
                }
            }));
        }
        List<ColetaBruta> feitas = new ArrayList<>();
        for (Future<ColetaBruta> f : emExecucao) {
            try {
                feitas.add(f.get());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (java.util.concurrent.ExecutionException e) {
                LOG.error("Coleta do clube {} terminou com erro inesperado", clubeId, e.getCause());
            }
        }
        return feitas;
    }

    /**
     * Roda de novo a janela de uma coleta, à mão (T019): nova coleta ligada à original, executada em
     * segundo plano. A original e o conteúdo dela ficam como estão.
     *
     * @return a nova coleta, ainda em andamento
     */
    public ColetaBruta reexecutar(UUID clubeId, UUID coletaId) {
        Tarefa tarefa = contexto.executarComo(
                clubeId,
                () -> transacao.execute(s -> {
                    ColetaBruta original = coletas.porId(clubeId, coletaId)
                            .orElseThrow(() -> new RecursoNaoEncontradoException("Coleta"));
                    if (original.status() == StatusDaColeta.EM_ANDAMENTO) {
                        throw new ConflitoException("Esta coleta ainda está em andamento.");
                    }
                    FonteDados fonte = fontes.porId(clubeId, original.fonteId())
                            .orElseThrow(() -> new RecursoNaoEncontradoException("Fonte"));
                    if (!fonte.ativa()) {
                        throw new ConflitoException("A fonte está pausada. Ative a fonte antes de coletar de novo.");
                    }
                    PartidaParaColeta partida = partidas.porId(clubeId, original.partidaId())
                            .orElseThrow(() -> new RecursoNaoEncontradoException("Partida"));
                    UUID nova = coletas.reservarReexecucao(original, Instant.now(relogio));
                    return new Tarefa(nova, fonte, new JanelaDeColeta(partida, original.antecedencia()));
                }));
        ColetaBruta nova = contexto.executarComo(
                clubeId,
                () -> transacao.execute(
                        s -> coletas.porId(clubeId, tarefa.coletaId()).orElseThrow()));
        threads.submit(() -> {
            try {
                executar(tarefa);
            } catch (RuntimeException e) {
                LOG.error("Reexecução da coleta {} terminou com erro inesperado", coletaId, e);
            }
        });
        return nova;
    }

    /**
     * Coleta na hora, fora dos horários da fonte (T035: a primeira coleta de uma fonte recém-vinculada).
     * A antecedência gravada é a real, entre agora e o início do jogo. Roda em segundo plano.
     *
     * @return a coleta reservada, ainda em andamento
     */
    public ColetaBruta coletarAgora(UUID clubeId, UUID fonteId, UUID partidaId) {
        Tarefa tarefa = contexto.executarComo(
                clubeId,
                () -> transacao.execute(s -> {
                    FonteDados fonte = fontes.porId(clubeId, fonteId)
                            .orElseThrow(() -> new RecursoNaoEncontradoException("Fonte"));
                    PartidaParaColeta partida = partidas.porId(clubeId, partidaId)
                            .orElseThrow(() -> new RecursoNaoEncontradoException("Partida"));
                    Instant agora = Instant.now(relogio);
                    Duration antecedencia =
                            Duration.between(agora, partida.dataHora()).truncatedTo(ChronoUnit.MINUTES);
                    if (antecedencia.isZero()) {
                        antecedencia = Duration.ofMinutes(-1);
                    }
                    JanelaDeColeta janela = new JanelaDeColeta(partida, antecedencia);
                    UUID id = coletas.reservar(clubeId, fonte.id(), janela, agora)
                            .orElseThrow(() -> new ConflitoException("Esta coleta já foi feita agora há pouco."));
                    return new Tarefa(id, fonte, janela);
                }));
        ColetaBruta nova = contexto.executarComo(
                clubeId,
                () -> transacao.execute(
                        s -> coletas.porId(clubeId, tarefa.coletaId()).orElseThrow()));
        threads.submit(() -> {
            try {
                executar(tarefa);
            } catch (RuntimeException e) {
                LOG.error("Coleta {} terminou com erro inesperado", tarefa.coletaId(), e);
            }
        });
        return nova;
    }

    /** Publica de novo os eventos de coletas que o broker não confirmou. */
    public int republicarPendentes(UUID clubeId) {
        Instant limite = Instant.now(relogio).minus(propriedades.republicarApos());
        List<ColetaBruta> pendentes = contexto.executarComo(
                clubeId, () -> transacao.execute(s -> coletas.comEventoPendente(clubeId, limite)));
        int publicados = 0;
        for (ColetaBruta coleta : pendentes == null ? List.<ColetaBruta>of() : pendentes) {
            if (publicar(coleta)) {
                publicados++;
            }
        }
        return publicados;
    }

    private record Tarefa(UUID coletaId, FonteDados fonte, JanelaDeColeta janela) {}

    private List<Tarefa> reservar(UUID clubeId) {
        Instant agora = Instant.now(relogio);
        List<FonteDados> ativas = fontes.ativas(clubeId);
        Duration horizonte = ativas.stream()
                .map(FonteDados::maiorAntecedencia)
                .max(Comparator.naturalOrder())
                .orElse(Duration.ZERO);
        Duration aposOJogo = ativas.stream()
                .map(FonteDados::maiorEsperaAposOJogo)
                .max(Comparator.naturalOrder())
                .orElse(Duration.ZERO);
        if (horizonte.isZero() && aposOJogo.isZero()) {
            return List.of();
        }
        // Janela depois do jogo que ficou para trás (sistema parado) ainda vale: o resultado segue útil.
        Instant desde = aposOJogo.isZero() ? agora : agora.minus(FonteDados.APOS_O_JOGO_MAXIMO);
        List<PartidaParaColeta> proximas = partidas.comInicioEntre(clubeId, desde, agora.plus(horizonte));
        List<Tarefa> tarefas = new ArrayList<>();
        for (FonteDados fonte : ativas) {
            for (JanelaDeColeta janela : PlanoDeColetas.devidas(fonte, proximas, agora)) {
                coletas.reservar(clubeId, fonte.id(), janela, agora)
                        .ifPresent(id -> tarefas.add(new Tarefa(id, fonte, janela)));
            }
        }
        return tarefas;
    }

    private ColetaBruta executar(Tarefa tarefa) {
        MDC.put("correlationId", "coleta-" + tarefa.coletaId());
        try {
            return executarComRegistro(tarefa);
        } finally {
            MDC.remove("correlationId");
        }
    }

    private ColetaBruta executarComRegistro(Tarefa tarefa) {
        long inicio = System.nanoTime();
        UUID clubeId = tarefa.fonte().clubeId();
        ConectorDeFonte conector =
                conectores.porCodigo(tarefa.fonte().conector()).orElse(null);
        ExecutorDeConector.Resultado resultado = conector == null
                ? new ExecutorDeConector.Resultado(
                        null, 0, "conector não instalado: " + tarefa.fonte().conector())
                : executor.executar(
                        conector,
                        new ContextoDeColeta(
                                clubeId,
                                tarefa.fonte(),
                                tarefa.janela().partida(),
                                tarefa.janela().antecedencia()));
        Instant agora = Instant.now(relogio);
        ColetaBruta coleta = contexto.executarComo(
                clubeId,
                () -> transacao.execute(s -> {
                    if (resultado.sucesso()) {
                        coletas.concluir(tarefa.coletaId(), resultado.dado(), resultado.tentativas(), agora);
                    } else {
                        coletas.falhar(tarefa.coletaId(), resultado.erro(), resultado.tentativas(), agora);
                    }
                    return coletas.porId(clubeId, tarefa.coletaId()).orElseThrow();
                }));
        long duracao = System.nanoTime() - inicio;
        String codigo = tarefa.fonte().conector();
        String desfecho = resultado.sucesso() ? "sucesso" : "falha";
        Timer.builder("gf.ingestao.coleta")
                .description("Duração de cada coleta, com novas tentativas")
                .tag("conector", codigo)
                .tag("resultado", desfecho)
                .register(metricas)
                .record(Duration.ofNanos(duracao));
        int bytes = resultado.sucesso() ? resultado.dado().conteudo().length : 0;
        if (resultado.sucesso()) {
            DistributionSummary.builder("gf.ingestao.coleta.bytes")
                    .description("Tamanho do conteúdo bruto recebido")
                    .baseUnit("bytes")
                    .tag("conector", codigo)
                    .register(metricas)
                    .record(bytes);
        }
        var registro = (resultado.sucesso() ? LOG.atInfo() : LOG.atWarn())
                .addKeyValue("coleta", tarefa.coletaId())
                .addKeyValue("clube", clubeId)
                .addKeyValue("fonte", tarefa.fonte().id())
                .addKeyValue("conector", codigo)
                .addKeyValue("resultado", desfecho)
                .addKeyValue("tentativas", resultado.tentativas())
                .addKeyValue("duracaoMs", Duration.ofNanos(duracao).toMillis())
                .addKeyValue("bytes", bytes);
        if (resultado.sucesso()) {
            registro.log("Coleta concluída");
        } else {
            registro.addKeyValue("erro", resultado.erro()).log("Coleta falhou");
        }
        publicar(coleta);
        return coleta;
    }

    private boolean publicar(ColetaBruta coleta) {
        try {
            publicador.publicar(EventoDeColeta.de(coleta));
        } catch (RuntimeException e) {
            LOG.warn("Evento da coleta {} não foi confirmado pelo broker; sai no próximo ciclo", coleta.id(), e);
            return false;
        }
        Instant agora = Instant.now(relogio);
        contexto.executarComo(
                coleta.clubeId(),
                () -> transacao.execute(s -> {
                    coletas.marcarEventoPublicado(coleta.id(), agora);
                    return null;
                }));
        return true;
    }

    @Override
    public void destroy() {
        threads.shutdownNow();
    }
}
