package br.com.gestaofutebol.identidade.adaptadores.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Código do aplicativo autenticador ou de recuperação. */
public record CodigoRequisicao(@NotBlank @Size(max = 20) String codigo) {

    @Override
    public String toString() {
        return "CodigoRequisicao[***]";
    }
}
