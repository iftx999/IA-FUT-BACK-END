package br.com.gestaofutebol.carga.dominio;

import java.util.UUID;

/**
 * Carga de treino ou minutos de partida do clube mudaram (evento dentro do processo). O monitor de
 * fadiga reavalia o elenco depois do commit.
 */
public record CargaAlterada(UUID clubeId) {}
