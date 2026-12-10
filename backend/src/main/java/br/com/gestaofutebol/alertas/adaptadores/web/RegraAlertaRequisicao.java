package br.com.gestaofutebol.alertas.adaptadores.web;

import br.com.gestaofutebol.alertas.dominio.Prioridade;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.Set;

record RegraAlertaRequisicao(
        @NotNull Prioridade prioridade, @NotEmpty Set<@NotNull Perfil> destinatarios, boolean ativa) {}
