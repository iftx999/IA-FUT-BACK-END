package br.com.gestaofutebol.ingestao.dominio;

import java.time.Instant;
import java.util.UUID;

/** Quem fez o quê e quando. {@code usuario} é o nome para exibição. */
public record AcaoNaColeta(
        UUID id, UUID usuarioId, String usuario, TipoDeAcao tipo, UUID alvoId, String descricao, Instant feitaEm) {}
