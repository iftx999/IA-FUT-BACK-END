package br.com.gestaofutebol.elenco.adaptadores.web;

import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Posicao;
import java.util.UUID;

/** Atleta em listas de outros módulos: só identificação, nunca status nem dado clínico. */
public record AtletaResumoResposta(UUID id, String nome, Posicao posicao) {

    public static AtletaResumoResposta de(Atleta a) {
        return new AtletaResumoResposta(a.id(), a.nome(), a.posicao());
    }
}
