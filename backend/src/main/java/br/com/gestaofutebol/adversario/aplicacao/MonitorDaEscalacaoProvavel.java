package br.com.gestaofutebol.adversario.aplicacao;

import br.com.gestaofutebol.adversario.dominio.EscalacaoProvavel;
import br.com.gestaofutebol.adversario.dominio.EscalacaoProvavelAlterada;
import br.com.gestaofutebol.adversario.dominio.EscalacoesVistas;
import br.com.gestaofutebol.adversario.dominio.EscalacoesVistas.Vista;
import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.Competicoes;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.Partidas;
import br.com.gestaofutebol.calendario.dominio.SituacaoPartida;
import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.clube.dominio.Clubes;
import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.clube.dominio.Times;
import br.com.gestaofutebol.compartilhado.aplicacao.Calendario;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.PublicadorDeEventos;
import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * A escalação provável é calculada na consulta (T029), então nada "muda" no banco quando sai uma notícia. O
 * monitor recalcula a do próximo jogo de cada clube, compara com a última que viu e publica {@link
 * EscalacaoProvavelAlterada} quando a formação ou algum titular muda. A primeira que vê é só o ponto de
 * partida, e ficar sem dado não é mudança.
 */
@Service
public class MonitorDaEscalacaoProvavel {

    private static final Logger LOG = LoggerFactory.getLogger(MonitorDaEscalacaoProvavel.class);
    private static final DateTimeFormatter QUANDO =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(Calendario.FUSO);

    private final EscalacaoProvavelServico escalacoes;
    private final EscalacoesVistas vistas;
    private final Partidas partidas;
    private final Competicoes competicoes;
    private final Clubes clubes;
    private final Times times;
    private final PublicadorDeEventos eventos;
    private final ContextoDeClube contexto;
    private final TransactionTemplate transacao;
    private final Clock relogio;

    MonitorDaEscalacaoProvavel(
            EscalacaoProvavelServico escalacoes,
            EscalacoesVistas vistas,
            Partidas partidas,
            Competicoes competicoes,
            Clubes clubes,
            Times times,
            PublicadorDeEventos eventos,
            ContextoDeClube contexto,
            PlatformTransactionManager transacoes,
            Clock relogio) {
        this.escalacoes = escalacoes;
        this.vistas = vistas;
        this.partidas = partidas;
        this.competicoes = competicoes;
        this.clubes = clubes;
        this.times = times;
        this.eventos = eventos;
        this.contexto = contexto;
        this.transacao = new TransactionTemplate(transacoes);
        this.transacao.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.relogio = relogio;
    }

    /** @return a mudança publicada agora, se houve */
    public Optional<EscalacaoProvavel.Mudanca> reavaliar(UUID clubeId) {
        Optional<EscalacaoProvavel.Mudanca> mudanca =
                contexto.executarComo(clubeId, () -> transacao.execute(s -> comparar(clubeId)));
        return mudanca == null ? Optional.empty() : mudanca;
    }

    /** Chamado pelo agendador. */
    public void reavaliarTodos() {
        for (UUID clubeId : vistas.clubesComJogo()) {
            try {
                reavaliar(clubeId);
            } catch (RuntimeException e) {
                LOG.error("Escalação provável do adversário do clube {} falhou", clubeId, e);
            }
        }
    }

    private Optional<EscalacaoProvavel.Mudanca> comparar(UUID clubeId) {
        Instant agora = Instant.now(relogio);
        Optional<Partida> proxima = proximoJogo(clubeId, agora);
        if (proxima.isEmpty()) {
            return Optional.empty();
        }
        Partida partida = proxima.get();
        vistas.travar(clubeId, partida.id());
        EscalacaoProvavel atual = escalacoes.calcularSemChecarPerfil(partida.id());
        if (!atual.temDado()) {
            return Optional.empty();
        }
        Optional<Vista> ultima = vistas.ultima(clubeId, partida.id());
        if (ultima.isEmpty()) {
            vistas.gravar(clubeId, partida.id(), new Vista(1, atual.resumo()), agora);
            return Optional.empty();
        }
        EscalacaoProvavel.Mudanca mudanca = atual.resumo().desde(ultima.get().resumo());
        if (!mudanca.houve()) {
            return Optional.empty();
        }
        int versao = ultima.get().versao() + 1;
        vistas.gravar(clubeId, partida.id(), new Vista(versao, atual.resumo()), agora);
        eventos.publicar(new EscalacaoProvavelAlterada(
                UUID.randomUUID(),
                clubeId,
                partida.id(),
                versao,
                atual.adversarioNome(),
                descrever(partida),
                mudanca.entraram(),
                mudanca.sairam(),
                mudanca.formacaoAntes(),
                mudanca.formacaoAgora(),
                agora));
        return Optional.of(mudanca);
    }

    private Optional<Partida> proximoJogo(UUID clubeId, Instant agora) {
        Optional<Clube> clube = clubes.porId(clubeId);
        if (clube.isEmpty()) {
            return Optional.empty();
        }
        List<UUID> doClube =
                competicoes.doClube(clubeId).stream().map(Competicao::id).toList();
        return partidas.doTime(clubeId, clube.get().timeId(), doClube).stream()
                .filter(p ->
                        p.situacao() == SituacaoPartida.AGENDADA && p.dataHora().isAfter(agora))
                .min(Comparator.comparing(Partida::dataHora).thenComparing(Partida::id));
    }

    private String descrever(Partida p) {
        Map<UUID, String> nomes = times.porIds(List.of(p.mandanteId(), p.visitanteId())).stream()
                .collect(Collectors.toMap(Time::id, Time::nome));
        return nomes.get(p.mandanteId()) + " x " + nomes.get(p.visitanteId()) + " · " + QUANDO.format(p.dataHora());
    }
}
