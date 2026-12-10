package br.com.gestaofutebol.disciplina.adaptadores.web;

import br.com.gestaofutebol.disciplina.dominio.Cartao;
import br.com.gestaofutebol.disciplina.dominio.TipoCartao;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** Dois amarelos na mesma partida: lançar dois cartões AMARELO (a expulsão é deduzida). */
public record CartaoRequisicao(
        @NotNull UUID atletaId,
        @NotNull TipoCartao tipo,

        @Min(0)
        @Max(Cartao.MINUTO_MAXIMO)
        @Schema(
                types = {"integer", "null"},
                description = "Opcional")
        Integer minuto) {}
