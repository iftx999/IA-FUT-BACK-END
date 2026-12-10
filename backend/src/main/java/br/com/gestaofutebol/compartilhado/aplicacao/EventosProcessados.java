package br.com.gestaofutebol.compartilhado.aplicacao;

import java.util.UUID;

/** Memória dos consumidores: garante que reprocessar o mesmo evento não duplica dados. */
public interface EventosProcessados {

    /** @return {@code true} se é a primeira vez que {@code consumidor} vê o evento */
    boolean registrar(String consumidor, UUID eventoId, UUID clubeId);

    /** {@code consumidor} já processou o evento. */
    boolean processado(String consumidor, UUID eventoId);
}
