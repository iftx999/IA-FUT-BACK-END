package br.com.gestaofutebol.clube.dominio;

import java.util.Optional;
import java.util.UUID;

/** Porta de persistência de clubes. Sujeita ao isolamento: só enxerga o clube do contexto. */
public interface Clubes {

    Optional<Clube> porId(UUID id);

    Clube salvar(Clube clube);
}
