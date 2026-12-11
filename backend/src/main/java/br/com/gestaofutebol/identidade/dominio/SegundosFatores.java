package br.com.gestaofutebol.identidade.dominio;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Porta da verificação em duas etapas. Não depende do clube: é lida no login. Segredo e códigos são
 * protegidos por quem grava.
 */
public interface SegundosFatores {

    Optional<SegundoFator> doUsuario(UUID usuarioId);

    boolean ativo(UUID usuarioId);

    Set<UUID> ativos(Collection<UUID> usuarioIds);

    /** Guarda um segredo ainda não confirmado, no lugar do anterior. Nunca troca um já ativo. */
    void iniciar(UUID usuarioId, String segredo, Instant agora);

    /** @return falso se já estava ativo ou se o código veio de um intervalo já usado */
    boolean ativar(UUID usuarioId, long passo, Instant agora);

    /** Gasta o código do intervalo. Só uma chamada concorrente recebe {@code true}. */
    boolean usarPasso(UUID usuarioId, long passo);

    void trocarCodigos(UUID usuarioId, List<String> codigos);

    /** Gasta o código de recuperação. Só uma chamada concorrente recebe {@code true}. */
    boolean usarCodigo(UUID usuarioId, String codigo, Instant agora);

    int codigosRestantes(UUID usuarioId);

    /** @return falso se não havia verificação ativa */
    boolean remover(UUID usuarioId);
}
