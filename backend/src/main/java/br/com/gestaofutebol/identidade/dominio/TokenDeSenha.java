package br.com.gestaofutebol.identidade.dominio;

import java.time.Instant;
import java.util.UUID;

/** Link de uso único para definir a senha. Só o hash do valor é guardado. */
public record TokenDeSenha(UUID id, UUID usuarioId, TipoDeTokenDeSenha tipo, Instant criadoEm, Instant expiraEm) {}
