package br.com.gestaofutebol.alertas.adaptadores.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

record CodigoDoWhatsappRequisicao(
        @NotNull @Pattern(regexp = "\\d{6}", message = "o código tem 6 números")
        String codigo) {

    @Override
    public String toString() {
        return "CodigoDoWhatsappRequisicao[***]";
    }
}
