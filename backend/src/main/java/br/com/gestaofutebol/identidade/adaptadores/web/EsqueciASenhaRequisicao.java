package br.com.gestaofutebol.identidade.adaptadores.web;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EsqueciASenhaRequisicao(
        @NotBlank @Email @Size(max = 254) String email) {

    @Override
    public String toString() {
        return "EsqueciASenhaRequisicao[***]";
    }
}
