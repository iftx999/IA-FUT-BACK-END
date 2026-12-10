package br.com.gestaofutebol.alertas.dominio;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Alerta entregue a um usuário. {@code painel}: aparece no sino. {@code emailEnviarEm}: quando o
 * e-mail pode sair (nulo se o usuário não quer e-mail ou o canal está desligado); o envio em si é
 * do despacho de e-mails, depois do commit. {@code link}: caminho no app que o alerta abre (relatório,
 * por exemplo), ou nulo.
 */
public record Notificacao(
        UUID id,
        UUID clubeId,
        UUID usuarioId,
        TipoAlerta tipo,
        Prioridade prioridade,
        UUID atletaId,
        String chave,
        String titulo,
        String mensagem,
        String link,
        boolean painel,
        Instant criadaEm,
        Instant lidaEm,
        Instant emailEnviarEm,
        Instant emailEnviadoEm) {

    public Notificacao {
        Objects.requireNonNull(id);
        Objects.requireNonNull(usuarioId);
        Objects.requireNonNull(tipo);
        Objects.requireNonNull(chave);
    }

    public boolean lida() {
        return lidaEm != null;
    }

    public Notificacao lidaEm(Instant quando) {
        return lida()
                ? this
                : new Notificacao(
                        id,
                        clubeId,
                        usuarioId,
                        tipo,
                        prioridade,
                        atletaId,
                        chave,
                        titulo,
                        mensagem,
                        link,
                        painel,
                        criadaEm,
                        quando,
                        emailEnviarEm,
                        emailEnviadoEm);
    }
}
