package br.com.gestaofutebol.carga.adaptadores.web;

import br.com.gestaofutebol.carga.dominio.CargaTreino;
import br.com.gestaofutebol.carga.dominio.OrigemDaCarga;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record CargaTreinoResposta(
        UUID id,
        UUID atletaId,
        LocalDate data,
        int sessao,
        int minutos,
        BigDecimal carga,
        @Schema(types = {"integer", "null"}) Integer pse,
        OrigemDaCarga origem) {

    static CargaTreinoResposta de(CargaTreino c) {
        return new CargaTreinoResposta(
                c.id(), c.atletaId(), c.data(), c.sessao(), c.minutos(), c.carga(), c.pse(), c.origem());
    }
}
