package br.com.gestaofutebol.identidade.adaptadores.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LinkDeSenhaRequisicao(
        @NotBlank @Size(max = 100) String token) {

    @Override
    public String toString() {
        return "LinkDeSenhaRequisicao[***]";
    }
}
