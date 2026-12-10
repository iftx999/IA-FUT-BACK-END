package br.com.gestaofutebol.medico.adaptadores.web;

import br.com.gestaofutebol.medico.dominio.SituacaoLesao;
import jakarta.validation.constraints.NotNull;

public record SituacaoLesaoRequisicao(@NotNull SituacaoLesao situacao) {}
