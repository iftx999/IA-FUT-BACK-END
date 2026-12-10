package br.com.gestaofutebol.importacao.adaptadores.web;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** O item do sistema (competição, time ou atleta) que corresponde ao nome da fonte. */
public record LigacaoDeNomeRequisicao(@NotNull UUID entidadeId) {}
