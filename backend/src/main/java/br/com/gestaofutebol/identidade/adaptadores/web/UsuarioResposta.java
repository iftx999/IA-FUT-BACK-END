package br.com.gestaofutebol.identidade.adaptadores.web;

import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

public record UsuarioResposta(
        UUID id,
        String nome,
        String email,
        Perfil perfil,

        @Schema(description = "O perfil exige a verificação em duas etapas: até ativar, nada mais responde.")
        boolean deveAtivarDuasEtapas) {

    static UsuarioResposta de(Usuario u, boolean deveAtivarDuasEtapas) {
        return new UsuarioResposta(u.id(), u.nome(), u.email(), u.perfil(), deveAtivarDuasEtapas);
    }
}
