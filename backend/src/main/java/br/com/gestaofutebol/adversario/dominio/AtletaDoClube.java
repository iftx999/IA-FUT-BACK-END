package br.com.gestaofutebol.adversario.dominio;

import java.util.Objects;
import java.util.UUID;

/** Atleta do próprio clube com situação que pede atenção (o apto não entra). */
public record AtletaDoClube(UUID id, String nome, SituacaoNoElenco situacao) {

    public AtletaDoClube {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(nome, "nome");
        Objects.requireNonNull(situacao, "situacao");
    }
}
