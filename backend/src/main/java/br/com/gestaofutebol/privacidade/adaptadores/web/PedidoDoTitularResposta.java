package br.com.gestaofutebol.privacidade.adaptadores.web;

import br.com.gestaofutebol.privacidade.aplicacao.PedidosDoTitularServico.PedidoDetalhado;
import br.com.gestaofutebol.privacidade.dominio.PedidoDoTitular;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

record PedidoDoTitularResposta(
        UUID id,
        UUID atletaId,
        String atletaNome,
        PedidoDoTitular.Tipo tipo,
        @Schema(nullable = true) String detalhe,
        LocalDate recebidoEm,
        LocalDate prazo,

        @Schema(description = "Aberto depois do último dia do prazo.")
        boolean vencido,

        PedidoDoTitular.Situacao situacao,
        String registradoPor,
        @Schema(nullable = true) String resposta,
        @Schema(nullable = true) String concluidoPor,
        @Schema(nullable = true) Instant concluidoEm) {

    static PedidoDoTitularResposta de(PedidoDetalhado item) {
        PedidoDoTitular p = item.pedido();
        return new PedidoDoTitularResposta(
                p.id(),
                p.atletaId(),
                item.atleta(),
                p.tipo(),
                p.detalhe(),
                p.recebidoEm(),
                p.prazo(),
                item.vencido(),
                p.situacao(),
                item.registradoPor(),
                p.resposta(),
                item.concluidoPor(),
                p.concluidoEm());
    }
}
