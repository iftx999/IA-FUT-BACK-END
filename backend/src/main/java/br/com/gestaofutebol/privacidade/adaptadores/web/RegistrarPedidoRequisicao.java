package br.com.gestaofutebol.privacidade.adaptadores.web;

import br.com.gestaofutebol.privacidade.dominio.PedidoDoTitular;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

record RegistrarPedidoRequisicao(
        @NotNull PedidoDoTitular.Tipo tipo,

        @Schema(description = "O que o atleta pediu. Obrigatório na correção. Sem dado clínico.")
        @Size(max = PedidoDoTitular.TAMANHO_MAXIMO_DO_TEXTO)
        String detalhe,

        @NotNull LocalDate recebidoEm) {}
