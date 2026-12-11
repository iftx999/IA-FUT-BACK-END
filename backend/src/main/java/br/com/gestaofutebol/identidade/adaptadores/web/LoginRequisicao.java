package br.com.gestaofutebol.identidade.adaptadores.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequisicao(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(max = 72) String senha,

        @Schema(description = "Código da verificação em duas etapas ou de recuperação, para quem a ativou.")
        @Size(max = 20)
        String codigo) {

    /** A senha nunca aparece em log, nem por acidente. */
    @Override
    public String toString() {
        return "LoginRequisicao[email=***, senha=***, codigo=***]";
    }
}
