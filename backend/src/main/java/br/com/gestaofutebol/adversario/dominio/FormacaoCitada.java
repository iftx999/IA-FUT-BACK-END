package br.com.gestaofutebol.adversario.dominio;

import java.util.List;
import java.util.UUID;

/** Formação e os fatos (provável escalação ou mudança tática) que a citaram. */
public record FormacaoCitada(String formacao, int citacoes, List<UUID> fatos) {

    public FormacaoCitada {
        fatos = List.copyOf(fatos);
    }
}
