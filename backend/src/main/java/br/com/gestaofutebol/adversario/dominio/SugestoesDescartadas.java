package br.com.gestaofutebol.adversario.dominio;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Descartes da comissão (T030). Nada se apaga: restaurar marca a linha e mantém o histórico. */
public interface SugestoesDescartadas {

    /** Descartes em vigor na partida. */
    List<SugestaoDescartada> daPartida(UUID clubeId, UUID partidaId);

    /** Se a mesma sugestão já está descartada, não muda nada: vale o primeiro descarte. */
    void descartar(UUID clubeId, SugestaoDescartada sugestao);

    void restaurar(UUID clubeId, UUID partidaId, String chave, UUID por, Instant em);
}
