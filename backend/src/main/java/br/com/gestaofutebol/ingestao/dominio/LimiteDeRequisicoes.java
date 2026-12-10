package br.com.gestaofutebol.ingestao.dominio;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Janela deslizante: no máximo {@code limite} requisições em qualquer intervalo de {@code periodo}.
 * Um por conector, compartilhado entre clubes (o limite é do provedor).
 */
public final class LimiteDeRequisicoes {

    private final int limite;
    private final Duration periodo;
    private final Deque<Instant> reservas = new ArrayDeque<>();

    public LimiteDeRequisicoes(int limite, Duration periodo) {
        if (limite < 1) {
            throw new IllegalArgumentException("o limite é no mínimo 1 requisição");
        }
        if (periodo.isNegative() || periodo.isZero()) {
            throw new IllegalArgumentException("período inválido");
        }
        this.limite = limite;
        this.periodo = periodo;
    }

    /**
     * Reserva a próxima vaga e devolve quanto esperar antes de usá-la ({@link Duration#ZERO} se já
     * pode).
     */
    public synchronized Duration reservar(Instant agora) {
        while (!reservas.isEmpty() && !reservas.peekFirst().plus(periodo).isAfter(agora)) {
            reservas.pollFirst();
        }
        Instant vaga = agora;
        if (reservas.size() >= limite) {
            // A vaga abre quando sair a reserva que está "limite" posições antes desta.
            Instant[] fila = reservas.toArray(Instant[]::new);
            vaga = fila[fila.length - limite].plus(periodo);
            if (vaga.isBefore(agora)) {
                vaga = agora;
            }
        }
        reservas.addLast(vaga);
        return Duration.between(agora, vaga);
    }
}
