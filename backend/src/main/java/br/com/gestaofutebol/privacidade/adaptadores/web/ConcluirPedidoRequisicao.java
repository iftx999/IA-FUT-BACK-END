package br.com.gestaofutebol.privacidade.adaptadores.web;

import br.com.gestaofutebol.privacidade.dominio.PedidoDoTitular;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

record ConcluirPedidoRequisicao(
        @Schema(description = "ATENDIDO ou RECUSADO") @NotNull
        PedidoDoTitular.Situacao situacao,

        @Schema(description = "O que foi respondido ao atleta. Sem dado clínico.")
        @NotBlank
        @Size(max = PedidoDoTitular.TAMANHO_MAXIMO_DO_TEXTO)
        String resposta) {}
