package br.com.gestaofutebol.identidade.adaptadores.web;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequisicao(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(max = 72) String senha) {

    /** A senha nunca aparece em log, nem por acidente. */
    @Override
    public String toString() {
        return "LoginRequisicao[email=***, senha=***]";
    }
}
