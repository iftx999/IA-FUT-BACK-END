package br.com.gestaofutebol.identidade.adaptadores.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DefinirSenhaRequisicao(
        @NotBlank @Size(max = 100) String token,
        @NotBlank @Size(max = 200) String senha) {

    @Override
    public String toString() {
        return "DefinirSenhaRequisicao[***]";
    }
}
