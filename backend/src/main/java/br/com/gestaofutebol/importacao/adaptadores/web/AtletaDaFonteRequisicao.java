package br.com.gestaofutebol.importacao.adaptadores.web;

import br.com.gestaofutebol.elenco.dominio.Posicao;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import java.time.LocalDate;

/** Posição e data confirmadas pelo gestor ao adicionar um atleta da fonte ao elenco. */
public record AtletaDaFonteRequisicao(
        @Schema(description = "Temporada da lista (para devolver a linha atualizada)") @NotNull @Min(1900) @Max(2100)
        Integer temporada,

        @NotNull Posicao posicao,
        @NotNull @Past LocalDate dataNascimento) {}
