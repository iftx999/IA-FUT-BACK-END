package br.com.gestaofutebol.identidade.dominio;

import java.time.Instant;
import java.util.UUID;

/** Verificação em duas etapas de um usuário. Só vale no login depois de ativada. */
public record SegundoFator(UUID usuarioId, String segredo, Instant ativadoEm) {

    public boolean ativo() {
        return ativadoEm != null;
    }

    @Override
    public String toString() {
        return "SegundoFator[usuarioId=" + usuarioId + ", ativo=" + ativo() + "]";
    }
}
