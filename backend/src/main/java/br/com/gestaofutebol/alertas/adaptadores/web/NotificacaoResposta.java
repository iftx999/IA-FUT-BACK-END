package br.com.gestaofutebol.alertas.adaptadores.web;

import br.com.gestaofutebol.alertas.dominio.Notificacao;
import br.com.gestaofutebol.alertas.dominio.Prioridade;
import br.com.gestaofutebol.alertas.dominio.TipoAlerta;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/** Alerta do painel. Lesão e retorno trazem só status e previsão: nunca dado clínico. */
public record NotificacaoResposta(
        UUID id,
        TipoAlerta tipo,
        Prioridade prioridade,
        String titulo,
        String mensagem,

        @Schema(
                types = {"string", "null"},
                description =
                        "Caminho no app que o alerta abre (ex.: o relatório do adversário); nulo se não abre nada")
        String link,

        @Schema(
                types = {"string", "null"},
                format = "uuid")
        UUID atletaId,

        Instant criadaEm,

        @Schema(
                types = {"string", "null"},
                format = "date-time",
                description = "Nula enquanto não lida")
        Instant lidaEm) {

    static NotificacaoResposta de(Notificacao n) {
        return new NotificacaoResposta(
                n.id(),
                n.tipo(),
                n.prioridade(),
                n.titulo(),
                n.mensagem(),
                n.link(),
                n.atletaId(),
                n.criadaEm(),
                n.lidaEm());
    }
}
