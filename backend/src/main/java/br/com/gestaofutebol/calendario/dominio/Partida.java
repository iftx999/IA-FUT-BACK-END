package br.com.gestaofutebol.calendario.dominio;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Partida de uma competição. Regras:
 *
 * <ul>
 *   <li>mandante e visitante são times diferentes;
 *   <li>só partida em andamento ou encerrada tem placar, e a encerrada é obrigada a ter;
 *   <li>a primeira vez que a partida fica ENCERRADA gera {@link PartidaEncerrada}; nunca mais depois;
 *   <li>{@code resultadoManual} diz se situação e placar foram lançados à mão (e ainda não conferidos por
 *       uma fonte, T015) ou vieram da importação.
 * </ul>
 */
public record Partida(
        UUID id,
        UUID clubeId,
        UUID competicaoId,
        UUID rodadaId,
        Instant dataHora,
        UUID mandanteId,
        UUID visitanteId,
        SituacaoPartida situacao,
        Placar placar,
        boolean encerramentoPublicado,
        boolean resultadoManual) {

    /** {@code placar} é nulo enquanto a partida não começou. */
    public Partida {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(clubeId, "clubeId");
        Objects.requireNonNull(competicaoId, "competicaoId");
        Objects.requireNonNull(rodadaId, "rodadaId");
        Objects.requireNonNull(dataHora, "dataHora");
        Objects.requireNonNull(mandanteId, "mandanteId");
        Objects.requireNonNull(visitanteId, "visitanteId");
        Objects.requireNonNull(situacao, "situacao");
        if (mandanteId.equals(visitanteId)) {
            throw new IllegalArgumentException("mandante e visitante devem ser times diferentes");
        }
        if (placar != null && !situacao.admitePlacar()) {
            throw new IllegalArgumentException("só partida em andamento ou encerrada tem placar");
        }
        if (placar == null && situacao == SituacaoPartida.ENCERRADA) {
            throw new IllegalArgumentException("partida encerrada precisa de placar");
        }
    }

    /** Partida nova, sempre AGENDADA e sem placar. */
    public static Partida agendada(Rodada rodada, Instant dataHora, UUID mandanteId, UUID visitanteId) {
        return new Partida(
                UUID.randomUUID(),
                rodada.clubeId(),
                rodada.competicaoId(),
                rodada.id(),
                dataHora,
                mandanteId,
                visitanteId,
                SituacaoPartida.AGENDADA,
                null,
                false,
                false);
    }

    /** Altera data, rodada e times. Não mexe em situação nem placar. */
    public Partida comDados(Rodada rodada, Instant novaDataHora, UUID novoMandante, UUID novoVisitante) {
        if (!rodada.competicaoId().equals(competicaoId)) {
            throw new IllegalArgumentException("a rodada precisa ser da mesma competição");
        }
        return new Partida(
                id,
                clubeId,
                competicaoId,
                rodada.id(),
                novaDataHora,
                novoMandante,
                novoVisitante,
                situacao,
                placar,
                encerramentoPublicado,
                resultadoManual);
    }

    /** Resultado lançado à mão (veja {@link #comResultado(SituacaoPartida, Placar, Instant, boolean)}). */
    public ResultadoRegistrado comResultado(SituacaoPartida novaSituacao, Placar novoPlacar, Instant agora) {
        return comResultado(novaSituacao, novoPlacar, agora, true);
    }

    /**
     * Registra situação e placar. Se a partida chega a ENCERRADA pela primeira vez, devolve o evento
     * a publicar; correções posteriores (novo placar, reabrir e encerrar de novo) não geram outro.
     *
     * @param manual lançado à mão; {@code false} quando vem (ou é confirmado) pela importação
     */
    public ResultadoRegistrado comResultado(
            SituacaoPartida novaSituacao, Placar novoPlacar, Instant agora, boolean manual) {
        boolean primeiroEncerramento = novaSituacao == SituacaoPartida.ENCERRADA && !encerramentoPublicado;
        Partida atualizada = new Partida(
                id,
                clubeId,
                competicaoId,
                rodadaId,
                dataHora,
                mandanteId,
                visitanteId,
                novaSituacao,
                novoPlacar,
                encerramentoPublicado || primeiroEncerramento,
                manual);
        Optional<PartidaEncerrada> evento = primeiroEncerramento
                ? Optional.of(
                        new PartidaEncerrada(id, clubeId, competicaoId, mandanteId, visitanteId, novoPlacar, agora))
                : Optional.empty();
        return new ResultadoRegistrado(atualizada, evento);
    }

    public Optional<Placar> placarOpcional() {
        return Optional.ofNullable(placar);
    }

    public boolean envolve(UUID timeId) {
        return mandanteId.equals(timeId) || visitanteId.equals(timeId);
    }

    /** Partida atualizada e, se for o primeiro encerramento, o evento a publicar. */
    public record ResultadoRegistrado(Partida partida, Optional<PartidaEncerrada> evento) {}
}
