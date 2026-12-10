package br.com.gestaofutebol.clube.dominio;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Porta do escudo do clube (um por clube). */
public interface Escudos {

    Optional<Escudo> doClube(UUID clubeId);

    /** Quando o escudo foi trocado pela última vez, sem carregar a imagem. */
    Optional<Instant> atualizadoEm(UUID clubeId);

    void salvar(Escudo escudo);

    void remover(UUID clubeId);
}
