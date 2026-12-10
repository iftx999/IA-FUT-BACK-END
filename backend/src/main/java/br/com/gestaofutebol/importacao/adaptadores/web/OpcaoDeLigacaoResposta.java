package br.com.gestaofutebol.importacao.adaptadores.web;

import br.com.gestaofutebol.importacao.aplicacao.RevisaoDeNomes;
import java.util.UUID;

/** Item do sistema que pode ser ligado a um nome da fonte. */
public record OpcaoDeLigacaoResposta(UUID id, String nome) {

    static OpcaoDeLigacaoResposta de(RevisaoDeNomes.Opcao o) {
        return new OpcaoDeLigacaoResposta(o.id(), o.nome());
    }
}
