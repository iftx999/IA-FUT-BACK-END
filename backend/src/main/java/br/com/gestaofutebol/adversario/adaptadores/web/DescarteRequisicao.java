package br.com.gestaofutebol.adversario.adaptadores.web;

import br.com.gestaofutebol.adversario.dominio.MotivoDoDescarte;
import jakarta.validation.constraints.NotNull;

record DescarteRequisicao(@NotNull MotivoDoDescarte motivo) {}
