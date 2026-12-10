package br.com.gestaofutebol.alertas.dominio.whatsapp;

import java.time.Instant;
import java.util.UUID;

/**
 * Consentimento de um usuário para receber alertas no WhatsApp (T031). Nasce pendente, com um código
 * mandado ao número informado, e só vale depois da confirmação: número digitado errado nunca recebe alerta.
 *
 * @param telefone nulo depois de encerrado (o número é descartado)
 * @param codigoResumo resumo do código de confirmação, nunca o código
 */
public record Consentimento(
        UUID id,
        UUID clubeId,
        UUID usuarioId,
        Telefone telefone,
        String ultimosDigitos,
        int termoVersao,
        Instant pedidoEm,
        String codigoResumo,
        Instant codigoExpiraEm,
        int codigoTentativas,
        Instant confirmadoEm) {

    /** Como o usuário saiu, ou por que o pedido deixou de valer. */
    public enum Encerramento {
        TELA_DE_PREFERENCIAS,
        RESPOSTA_NO_WHATSAPP,
        TROCA_DE_NUMERO,
        NOVO_PEDIDO
    }

    public boolean confirmado() {
        return confirmadoEm != null;
    }

    public boolean codigoVale(Instant agora, int maximoDeTentativas) {
        return !confirmado() && agora.isBefore(codigoExpiraEm) && codigoTentativas < maximoDeTentativas;
    }
}
