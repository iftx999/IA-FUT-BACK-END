package br.com.gestaofutebol.medico.adaptadores.web;

import br.com.gestaofutebol.medico.dominio.Tratamento;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record TratamentoRequisicao(
        @NotBlank @Size(max = Tratamento.TAMANHO_MAXIMO_PROTOCOLO)
        String protocolo,

        @NotNull LocalDate inicio,

        @Schema(
                types = {"string", "null"},
                format = "date",
                description = "Omitir enquanto o tratamento segue")
        LocalDate fim,

        @Schema(description = "Profissional que conduz") @NotBlank @Size(max = Tratamento.TAMANHO_MAXIMO_RESPONSAVEL)
        String responsavel) {}
