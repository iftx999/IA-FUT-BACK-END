package br.com.gestaofutebol.identidade.dominio;

import java.time.Instant;
import java.util.UUID;

/**
 * Registro da trilha. Sem autor quando foi a própria pessoa pelo link do e-mail ou a plataforma. Os perfis
 * só vêm preenchidos no convite e na mudança de perfil.
 */
public record EventoDeUsuario(
        UUID id,
        UUID clubeId,
        UUID usuarioId,
        UUID autorId,
        Tipo tipo,
        Perfil perfilAntes,
        Perfil perfilDepois,
        Instant ocorridoEm) {

    public enum Tipo {
        CONVIDADO,
        CONVITE_REENVIADO,
        CONVITE_ACEITO,
        NOME_ALTERADO,
        PERFIL_ALTERADO,
        DESATIVADO,
        REATIVADO,
        SENHA_TROCADA,
        SENHA_RECUPERADA,
        DUAS_ETAPAS_ATIVADAS,
        DUAS_ETAPAS_DESATIVADAS,
        /** Pelo gestor ou, sem autor, pela plataforma. */
        DUAS_ETAPAS_REMOVIDAS,
        CODIGOS_DE_RECUPERACAO_NOVOS,
        CODIGO_DE_RECUPERACAO_USADO
    }

    public static EventoDeUsuario de(Usuario usuario, UUID autorId, Tipo tipo, Instant agora) {
        return new EventoDeUsuario(
                UUID.randomUUID(), usuario.clubeId(), usuario.id(), autorId, tipo, null, null, agora);
    }

    public EventoDeUsuario comPerfis(Perfil antes, Perfil depois) {
        return new EventoDeUsuario(id, clubeId, usuarioId, autorId, tipo, antes, depois, ocorridoEm);
    }
}
