package br.com.gestaofutebol.adversario.adaptadores.web;

import br.com.gestaofutebol.identidade.dominio.Perfil;
import jakarta.validation.constraints.NotNull;
import java.util.Set;

/** Perfis liberados para ler o relatório, além dos que leem sempre. Vazio volta ao padrão. */
record AcessoAoRelatorioRequisicao(@NotNull Set<@NotNull Perfil> perfisLiberados) {}
