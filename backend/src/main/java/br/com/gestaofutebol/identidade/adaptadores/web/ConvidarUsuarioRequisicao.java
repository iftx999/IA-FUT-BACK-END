package br.com.gestaofutebol.identidade.adaptadores.web;

import br.com.gestaofutebol.identidade.dominio.Perfil;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ConvidarUsuarioRequisicao(
        @NotBlank @Size(max = 120) String nome,
        @NotBlank @Email @Size(max = 254) String email,
        @NotNull Perfil perfil) {}
