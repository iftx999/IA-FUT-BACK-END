package br.com.gestaofutebol.elenco.adaptadores.web;

import br.com.gestaofutebol.elenco.dominio.Contrato;
import java.time.LocalDate;
import java.util.UUID;

public record ContratoResposta(UUID atletaId, LocalDate inicio, LocalDate fim) {

    static ContratoResposta de(Contrato c) {
        return new ContratoResposta(c.atletaId(), c.inicio(), c.fim());
    }
}
