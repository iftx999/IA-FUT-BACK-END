package br.com.gestaofutebol.elenco.adaptadores.web;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record ContratoRequisicao(
        @NotNull LocalDate inicio, @NotNull LocalDate fim) {}
