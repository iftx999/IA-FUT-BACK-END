package br.com.gestaofutebol.ingestao.adaptadores.web;

import jakarta.validation.constraints.NotNull;

/** Pausar ({@code false}) ou ativar ({@code true}) a fonte. */
public record SituacaoDaFonteRequisicao(@NotNull Boolean ativa) {}
