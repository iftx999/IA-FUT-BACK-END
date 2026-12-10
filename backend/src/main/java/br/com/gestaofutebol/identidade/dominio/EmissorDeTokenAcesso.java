package br.com.gestaofutebol.identidade.dominio;

import java.time.Instant;

/** Porta para emitir o token de acesso. */
public interface EmissorDeTokenAcesso {

    TokenAcesso emitir(Usuario usuario, Instant agora);
}
