package br.com.gestaofutebol.calendario.adaptadores.web;

import br.com.gestaofutebol.calendario.dominio.CriterioDeDesempate;

public record CriterioResposta(CriterioDeDesempate criterio, String rotulo) {

    static CriterioResposta de(CriterioDeDesempate c) {
        return new CriterioResposta(c, c.rotulo());
    }
}
