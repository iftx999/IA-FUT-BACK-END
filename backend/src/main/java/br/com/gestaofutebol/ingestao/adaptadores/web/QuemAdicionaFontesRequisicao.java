package br.com.gestaofutebol.ingestao.adaptadores.web;

import br.com.gestaofutebol.ingestao.dominio.QuemAdicionaFontes;
import jakarta.validation.constraints.NotNull;

public record QuemAdicionaFontesRequisicao(@NotNull QuemAdicionaFontes quemAdiciona) {}
