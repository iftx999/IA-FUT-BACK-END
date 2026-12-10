package br.com.gestaofutebol.suporte;

import br.com.gestaofutebol.calendario.dominio.PartidaEncerrada;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.transaction.event.TransactionalEventListener;

/** Conta os {@link PartidaEncerrada} que saíram (depois do commit), por partida. */
@TestComponent
public class EncerramentosDePartida {

    private final Map<UUID, AtomicInteger> vezes = new ConcurrentHashMap<>();

    @TransactionalEventListener
    void aoEncerrar(PartidaEncerrada evento) {
        vezes.computeIfAbsent(evento.partidaId(), p -> new AtomicInteger()).incrementAndGet();
    }

    public int vezes(UUID partidaId) {
        AtomicInteger n = vezes.get(partidaId);
        return n == null ? 0 : n.get();
    }
}
