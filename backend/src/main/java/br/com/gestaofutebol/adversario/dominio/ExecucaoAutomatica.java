package br.com.gestaofutebol.adversario.dominio;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Uma execução do relatório automático (T026): o relatório inicial depois de uma partida encerrada, ou
 * uma revisão antes do jogo. É o estado que o agendador leva adiante a cada passada.
 *
 * @param partidaEncerradaId a partida cujo encerramento abriu o ciclo
 * @param partidaId o próximo jogo; nulo enquanto o inicial aguarda o calendário
 * @param marco antecedência da revisão; nulo no relatório inicial
 * @param coletas coletas disparadas pelo relatório inicial, que ele espera terminar
 * @param proximaTentativaEm depois de uma falha, quando tentar de novo; nulo sem falha
 * @param avisouSemJogo o analista já foi avisado de que não há próximo jogo
 */
public record ExecucaoAutomatica(
        UUID id,
        UUID clubeId,
        UUID partidaEncerradaId,
        UUID partidaId,
        Duration marco,
        SituacaoDaExecucao situacao,
        List<UUID> coletas,
        Instant coletaIniciadaEm,
        UUID relatorioId,
        int tentativas,
        String ultimoErro,
        Instant proximaTentativaEm,
        boolean avisouSemJogo,
        Instant criadaEm) {

    public ExecucaoAutomatica {
        Objects.requireNonNull(id);
        Objects.requireNonNull(clubeId);
        Objects.requireNonNull(partidaEncerradaId);
        Objects.requireNonNull(situacao);
        coletas = List.copyOf(coletas);
    }

    public boolean inicial() {
        return marco == null;
    }

    /** O ciclo da revisão é o mesmo do relatório inicial: o da partida encerrada. */
    public UUID cicloId() {
        return partidaEncerradaId;
    }

    public enum SituacaoDaExecucao {
        /** Relatório inicial sem próximo jogo no calendário. */
        AGUARDANDO_JOGO,
        /** Revisão esperando o marco. */
        AGENDADA,
        /** Relatório inicial esperando as coletas que disparou. */
        COLETANDO,
        CONCLUIDA,
        /** Esgotou as tentativas. */
        FALHOU,
        /** Não há o que preparar (jogo posterior encerrado, jogo já começou, confronto já coberto). */
        DESCARTADA;

        public boolean aberta() {
            return this == AGUARDANDO_JOGO || this == AGENDADA || this == COLETANDO;
        }
    }
}
