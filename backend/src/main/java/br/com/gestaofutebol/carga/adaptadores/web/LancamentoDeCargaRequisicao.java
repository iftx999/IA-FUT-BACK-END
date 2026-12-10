package br.com.gestaofutebol.carga.adaptadores.web;

import br.com.gestaofutebol.carga.aplicacao.CargaServico.Lancamento;
import br.com.gestaofutebol.carga.dominio.CargaTreino;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Uma sessão de treino lançada para um ou mais atletas (lançamento em grupo). */
public record LancamentoDeCargaRequisicao(
        @NotNull LocalDate data,

        @Schema(description = "Sessão do dia, de 1 a 3. Padrão: 1") @Min(1) @Max(CargaTreino.SESSOES_POR_DIA)
        Integer sessao,

        @NotEmpty @Size(max = 100) List<@Valid @NotNull AtletaDoLancamentoRequisicao> atletas) {

    public record AtletaDoLancamentoRequisicao(
            @NotNull UUID atletaId,

            @NotNull @Min(1) @Max(CargaTreino.MINUTOS_MAXIMOS)
            Integer minutos,

            @Schema(description = "Valor definido pela preparação física (ex.: PSE × minutos)")
            @NotNull
            @DecimalMin("0")
            @DecimalMax("999999.99")
            @Digits(integer = 6, fraction = 2)
            BigDecimal carga,

            @Schema(
                    types = {"integer", "null"},
                    description = "Esforço percebido, de 0 a 10")
            @Min(0)
            @Max(CargaTreino.PSE_MAXIMA)
            Integer pse) {}

    int sessaoOuPadrao() {
        return sessao == null ? 1 : sessao;
    }

    List<Lancamento> paraLancamentos() {
        return atletas.stream()
                .map(a -> new Lancamento(a.atletaId(), a.minutos(), a.carga(), a.pse()))
                .toList();
    }
}
