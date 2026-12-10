package br.com.gestaofutebol.ingestao.adaptadores.web;

import br.com.gestaofutebol.ingestao.aplicacao.FonteDadosServico.DadosDaFonte;
import br.com.gestaofutebol.ingestao.dominio.FonteDados;
import br.com.gestaofutebol.ingestao.dominio.ModoDeUso;
import br.com.gestaofutebol.ingestao.dominio.TipoDeFonte;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

public record FonteDadosRequisicao(
        @NotBlank @Size(max = 120) String nome,
        @NotNull TipoDeFonte tipo,
        @Schema(types = {"string", "null"}) @Size(max = 500) String url,

        @Schema(description = "Código do conector que busca o dado (GET /fontes/conectores)") @NotBlank @Size(max = 60)
        String conector,

        @Schema(
                types = {"number", "null"},
                description = "De 0 a 1. Vazio: o padrão do tipo (ao adicionar) ou o atual (ao alterar)")
        @DecimalMin("0")
        @DecimalMax("1")
        @Digits(integer = 1, fraction = 2)
        BigDecimal pesoDeConfianca,

        @Schema(
                types = {"string", "null"},
                description = "Vazio: o padrão do tipo. Imprensa sempre nasce SO_ALERTAR")
        ModoDeUso modoDeUso,

        @NotNull Boolean ativa,

        @Schema(
                description = "Horários de coleta em minutos antes do jogo. Ex.: [2880, 1440, 120] = 48 h, 24 h e 2 h"
                        + " antes. Negativo é depois do início, para buscar o resultado: -180 = 3 h depois")
        @NotNull
        @Size(max = FonteDados.MAXIMO_DE_ANTECEDENCIAS)
        List<@NotNull @Min(-10_080) @Max(43_200) Integer> antecedenciasMin,

        @Schema(
                types = {"boolean", "null"},
                description = "Ao adicionar: quem adiciona confirma que o clube tem direito de coletar desta fonte"
                        + " (termos de uso). Obrigatório e verdadeiro no cadastro; ignorado ao alterar")
        Boolean direitoDeColetaConfirmado) {

    DadosDaFonte paraDados() {
        return new DadosDaFonte(
                nome,
                tipo,
                url == null || url.isBlank() ? null : url.trim(),
                conector,
                pesoDeConfianca,
                modoDeUso,
                ativa,
                antecedenciasMin.stream().map(Duration::ofMinutes).toList());
    }
}
