package br.com.gestaofutebol.identidade.adaptadores.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TrocarSenhaRequisicao(
        @NotBlank @Size(max = 200) String senhaAtual,
        @NotBlank @Size(max = 200) String senhaNova) {

    @Override
    public String toString() {
        return "TrocarSenhaRequisicao[***]";
    }
}
