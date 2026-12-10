package br.com.gestaofutebol.identidade.adaptadores.web;

import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import java.util.UUID;

public record UsuarioResposta(UUID id, String nome, String email, Perfil perfil) {

    static UsuarioResposta de(Usuario u) {
        return new UsuarioResposta(u.id(), u.nome(), u.email(), u.perfil());
    }
}
