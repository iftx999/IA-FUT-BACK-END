package br.com.gestaofutebol.alertas.adaptadores.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

record PedidoDeWhatsappRequisicao(
        @Schema(description = "Com DDD; de fora do Brasil, com + e o código do país") @NotBlank @Size(max = 30)
        String telefone,

        @AssertTrue(message = "é preciso aceitar a autorização")
        boolean aceito,

        @Schema(description = "Versão do texto que o usuário leu") @Min(1)
        int termoVersao) {

    /** Sem o número. */
    @Override
    public String toString() {
        return "PedidoDeWhatsappRequisicao[aceito=" + aceito + ", termoVersao=" + termoVersao + "]";
    }
}
