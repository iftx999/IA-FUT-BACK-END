package br.com.gestaofutebol.medico.adaptadores.web;

import br.com.gestaofutebol.medico.dominio.Tratamento;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.UUID;

public record TratamentoResposta(
        UUID id,
        String protocolo,
        LocalDate inicio,

        @Schema(
                types = {"string", "null"},
                format = "date",
                description = "Nulo enquanto o tratamento segue")
        LocalDate fim,

        String responsavel) {

    static TratamentoResposta de(Tratamento t) {
        return new TratamentoResposta(t.id(), t.protocolo(), t.inicio(), t.fim(), t.responsavel());
    }
}
