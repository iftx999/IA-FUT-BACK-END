package br.com.gestaofutebol.medico.dominio;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Registro de auditoria: um usuário leu o detalhe clínico de um atleta. Sem conteúdo clínico. */
public record AcessoDadoMedico(UUID id, UUID clubeId, UUID usuarioId, UUID atletaId, Instant acessadoEm) {

    public AcessoDadoMedico {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(clubeId, "clubeId");
        Objects.requireNonNull(usuarioId, "usuarioId");
        Objects.requireNonNull(atletaId, "atletaId");
        Objects.requireNonNull(acessadoEm, "acessadoEm");
    }

    public static AcessoDadoMedico de(UUID clubeId, UUID usuarioId, UUID atletaId, Instant agora) {
        return new AcessoDadoMedico(UUID.randomUUID(), clubeId, usuarioId, atletaId, agora);
    }
}
