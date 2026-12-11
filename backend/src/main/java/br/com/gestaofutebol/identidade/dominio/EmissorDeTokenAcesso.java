package br.com.gestaofutebol.identidade.dominio;

import java.time.Instant;

/** Porta para emitir o token de acesso. */
public interface EmissorDeTokenAcesso {

    /** @param restrita sem perfil: só serve para ativar a verificação em duas etapas */
    TokenAcesso emitir(Usuario usuario, boolean restrita, Instant agora);
}
