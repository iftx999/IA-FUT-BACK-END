package br.com.gestaofutebol.adversario.dominio;

import br.com.gestaofutebol.adversario.dominio.ExecucaoAutomatica.SituacaoDaExecucao;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Execuções do relatório automático (T026). */
public interface ExecucoesAutomaticas {

    /**
     * Abre o relatório inicial da partida encerrada, se ainda não houver: o mesmo encerramento nunca
     * abre dois.
     *
     * @return {@code true} se abriu agora
     */
    boolean abrirInicial(UUID clubeId, UUID partidaEncerradaId, Instant agora);

    /** Agenda a revisão do marco para o mesmo ciclo (uma por marco). */
    void agendarRevisao(UUID clubeId, UUID partidaEncerradaId, UUID partidaId, Duration marco, Instant agora);

    Optional<ExecucaoAutomatica> porId(UUID clubeId, UUID id);

    /** Abertas do clube, travadas para quem as leva adiante (as já travadas ficam de fora). */
    List<ExecucaoAutomatica> abertasParaAvancar(UUID clubeId, Instant agora, int limite);

    /** Há relatório inicial (não descartado) para o jogo, de outro ciclo. */
    boolean jogoJaCoberto(UUID clubeId, UUID partidaId, UUID outraQue);

    /** Clubes com execução aberta (todos os clubes, para o agendador). */
    List<UUID> clubesComAbertas();

    void atualizar(ExecucaoAutomatica execucao, Instant agora);

    /** Da mais recente para a mais antiga. */
    List<ExecucaoAutomatica> doJogo(UUID clubeId, UUID partidaId);

    static ExecucaoAutomatica com(ExecucaoAutomatica e, SituacaoDaExecucao situacao) {
        return new ExecucaoAutomatica(
                e.id(),
                e.clubeId(),
                e.partidaEncerradaId(),
                e.partidaId(),
                e.marco(),
                situacao,
                e.coletas(),
                e.coletaIniciadaEm(),
                e.relatorioId(),
                e.tentativas(),
                e.ultimoErro(),
                e.proximaTentativaEm(),
                e.avisouSemJogo(),
                e.criadaEm());
    }
}
