package br.com.gestaofutebol.alertas.dominio.whatsapp;

import java.time.Instant;
import java.util.UUID;

/**
 * Uma mensagem do WhatsApp, sem número nem texto.
 *
 * @param notificacaoId nulo na mensagem do código de confirmação
 * @param motivo código do que aconteceu (do provedor ou nosso), nunca a mensagem de erro
 */
public record Envio(
        UUID id,
        UUID clubeId,
        UUID usuarioId,
        UUID notificacaoId,
        String modelo,
        SituacaoDoEnvio situacao,
        Instant enviarEm,
        int tentativas,
        String motivo,
        String idNoProvedor,
        Instant atualizadoEm) {

    public static Envio pendente(
            UUID clubeId, UUID usuarioId, UUID notificacaoId, String modelo, Instant enviarEm, Instant agora) {
        return new Envio(
                UUID.randomUUID(),
                clubeId,
                usuarioId,
                notificacaoId,
                modelo,
                SituacaoDoEnvio.PENDENTE,
                enviarEm,
                0,
                null,
                null,
                agora);
    }

    public Envio enviado(String idNoProvedor, Instant quando) {
        return com(SituacaoDoEnvio.ENVIADO, enviarEm, tentativas + 1, null, idNoProvedor, quando);
    }

    public Envio tentarDeNovo(Instant enviarEm, String motivo, Instant quando) {
        return com(SituacaoDoEnvio.PENDENTE, enviarEm, tentativas + 1, motivo, null, quando);
    }

    public Envio falhou(String motivo, Instant quando) {
        return com(SituacaoDoEnvio.FALHOU, enviarEm, tentativas + 1, motivo, idNoProvedor, quando);
    }

    /** Não chegou a sair: bloqueado pelo limite ou cancelado. */
    public Envio semEnviar(SituacaoDoEnvio situacao, String motivo, Instant quando) {
        return com(situacao, enviarEm, tentativas, motivo, null, quando);
    }

    public Envio retorno(SituacaoDoEnvio situacao, String motivo, Instant quando) {
        return com(situacao, enviarEm, tentativas, motivo, idNoProvedor, quando);
    }

    private Envio com(
            SituacaoDoEnvio situacao, Instant enviarEm, int tentativas, String motivo, String externo, Instant quando) {
        return new Envio(
                id, clubeId, usuarioId, notificacaoId, modelo, situacao, enviarEm, tentativas, motivo, externo, quando);
    }
}
