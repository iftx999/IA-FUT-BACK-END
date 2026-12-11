package br.com.gestaofutebol.identidade.adaptadores.web;

import java.util.List;

/** Mostrados uma vez: no banco só fica o resumo. */
public record CodigosDeRecuperacaoResposta(List<String> codigos) {

    @Override
    public String toString() {
        return "CodigosDeRecuperacaoResposta[***]";
    }
}
