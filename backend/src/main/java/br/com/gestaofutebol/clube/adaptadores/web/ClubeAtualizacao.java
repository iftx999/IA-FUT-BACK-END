package br.com.gestaofutebol.clube.adaptadores.web;

import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.clube.dominio.Serie;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ClubeAtualizacao(
        @NotBlank @Size(max = Clube.TAMANHO_MAXIMO_NOME) String nome,
        @NotNull Serie serie) {}
