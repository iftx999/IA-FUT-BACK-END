package br.com.gestaofutebol.identidade.dominio;

import java.util.List;
import java.util.UUID;

/** Porta da trilha dos usuários. Só inserção e leitura. */
public interface EventosDeUsuario {

    void registrar(EventoDeUsuario evento);

    /** Do mais novo para o mais antigo. */
    List<EventoDeUsuario> doUsuario(UUID clubeId, UUID usuarioId, int maximo);
}
