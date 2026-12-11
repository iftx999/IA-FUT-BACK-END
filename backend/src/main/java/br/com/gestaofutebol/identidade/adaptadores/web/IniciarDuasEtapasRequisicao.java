package br.com.gestaofutebol.identidade.adaptadores.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record IniciarDuasEtapasRequisicao(
        @NotBlank @Size(max = 200) String senha) {

    @Override
    public String toString() {
        return "IniciarDuasEtapasRequisicao[***]";
    }
}
