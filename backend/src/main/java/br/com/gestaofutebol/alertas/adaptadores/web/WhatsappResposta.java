package br.com.gestaofutebol.alertas.adaptadores.web;

import br.com.gestaofutebol.alertas.aplicacao.WhatsappServico;
import br.com.gestaofutebol.alertas.dominio.whatsapp.Consentimento;
import br.com.gestaofutebol.alertas.dominio.whatsapp.Telefone;
import br.com.gestaofutebol.alertas.dominio.whatsapp.TermoDeConsentimento;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

public record WhatsappResposta(
        @Schema(description = "Falso quando o ambiente não tem o WhatsApp configurado")
        boolean disponivel,

        @Schema(
                types = {"string", "null"},
                description = "Número ligado, mascarado. Nulo se o usuário não está no canal")
        String telefone,

        @Schema(
                types = {"string", "null"},
                format = "date-time",
                description = "Quando o número foi confirmado")
        Instant desde,

        @Schema(
                types = {"string", "null"},
                description = "Número que espera o código, mascarado")
        String aguardandoCodigo,

        @Schema(
                types = {"string", "null"},
                format = "date-time")
        Instant codigoExpiraEm,

        String termo,
        int termoVersao) {

    static WhatsappResposta de(WhatsappServico.Situacao s) {
        return new WhatsappResposta(
                s.disponivel(),
                s.ativo().map(WhatsappResposta::mascarado).orElse(null),
                s.ativo().map(Consentimento::confirmadoEm).orElse(null),
                s.pendente().map(WhatsappResposta::mascarado).orElse(null),
                s.pendente().map(Consentimento::codigoExpiraEm).orElse(null),
                TermoDeConsentimento.TEXTO,
                TermoDeConsentimento.VERSAO);
    }

    private static String mascarado(Consentimento c) {
        return Telefone.mascarar(c.ultimosDigitos());
    }
}
