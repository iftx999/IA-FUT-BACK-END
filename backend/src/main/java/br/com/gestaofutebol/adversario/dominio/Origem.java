package br.com.gestaofutebol.adversario.dominio;

import java.util.Objects;
import java.util.UUID;

/** Dado do banco de onde uma métrica saiu: uma partida, um fato verificado ou um atleta do clube. */
public record Origem(Tipo tipo, UUID id) {

    public enum Tipo {
        PARTIDA,
        FATO,
        /** Atleta do próprio clube (status do elenco). */
        ATLETA
    }

    public Origem {
        Objects.requireNonNull(tipo, "tipo");
        Objects.requireNonNull(id, "id");
    }

    public static Origem partida(UUID id) {
        return new Origem(Tipo.PARTIDA, id);
    }

    public static Origem fato(UUID id) {
        return new Origem(Tipo.FATO, id);
    }

    public static Origem atleta(UUID id) {
        return new Origem(Tipo.ATLETA, id);
    }
}
