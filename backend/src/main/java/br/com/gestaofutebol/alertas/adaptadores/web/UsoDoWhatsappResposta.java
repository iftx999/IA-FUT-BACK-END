package br.com.gestaofutebol.alertas.adaptadores.web;

import br.com.gestaofutebol.alertas.aplicacao.WhatsappServico;
import br.com.gestaofutebol.alertas.dominio.whatsapp.SituacaoDoEnvio;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

public record UsoDoWhatsappResposta(
        boolean disponivel,
        LocalDate dia,

        @Schema(description = "Mensagens aceitas pelo provedor hoje, contando os códigos de confirmação")
        int mensagens,

        int limite,

        @Schema(description = "Alertas que não saíram hoje porque o limite acabou")
        int bloqueadas,

        @Schema(description = "Alertas que o WhatsApp não entregou hoje")
        int falhas) {

    static UsoDoWhatsappResposta de(WhatsappServico.Uso u) {
        return new UsoDoWhatsappResposta(
                u.disponivel(),
                u.dia(),
                u.usadas(),
                u.limite(),
                u.porSituacao().getOrDefault(SituacaoDoEnvio.BLOQUEADO, 0),
                u.porSituacao().getOrDefault(SituacaoDoEnvio.FALHOU, 0));
    }
}
