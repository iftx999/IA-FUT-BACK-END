package br.com.gestaofutebol.alertas.dominio;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

public interface PreferenciasDeNotificacao {

    PreferenciasDoUsuario doUsuario(UUID clubeId, UUID usuarioId);

    Map<UUID, PreferenciasDoUsuario> dosUsuarios(UUID clubeId, Collection<UUID> usuarioIds);

    void salvar(UUID clubeId, PreferenciasDoUsuario preferencias);
}
