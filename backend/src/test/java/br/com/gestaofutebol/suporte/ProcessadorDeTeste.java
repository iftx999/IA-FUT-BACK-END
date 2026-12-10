package br.com.gestaofutebol.suporte;

import br.com.gestaofutebol.ingestao.dominio.ColetaConcluida;
import br.com.gestaofutebol.ingestao.dominio.ProcessadorDeColeta;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.boot.test.context.TestComponent;

/** Conta quantas vezes processou cada evento. Pode ser programado para falhar em uma fonte. */
@TestComponent
public class ProcessadorDeTeste implements ProcessadorDeColeta {

    private final Map<UUID, AtomicInteger> vezes = new ConcurrentHashMap<>();
    private final Set<UUID> fontesQueQuebram = ConcurrentHashMap.newKeySet();

    @Override
    public String nome() {
        return "processador-de-teste";
    }

    @Override
    public void processar(ColetaConcluida evento) {
        if (fontesQueQuebram.contains(evento.fonteId())) {
            throw new IllegalStateException("processador quebrado para a fonte " + evento.fonteId());
        }
        vezes.computeIfAbsent(evento.eventoId(), e -> new AtomicInteger()).incrementAndGet();
    }

    public int vezes(UUID eventoId) {
        AtomicInteger n = vezes.get(eventoId);
        return n == null ? 0 : n.get();
    }

    public void quebrarPara(UUID fonteId) {
        fontesQueQuebram.add(fonteId);
    }
}
