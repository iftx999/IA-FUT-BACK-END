package br.com.gestaofutebol.identidade.dominio;

import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Porta dos links de definir senha. Não depende do clube: são lidos antes do login. */
public interface TokensDeSenha {

    void salvar(TokenDeSenha token, String hash);

    /** Link ainda válido: não usado, não substituído e dentro da validade. */
    Optional<TokenDeSenha> valido(String hash, Instant agora);

    /** Encerra o link, se ainda for válido. Só uma chamada concorrente recebe {@code true}. */
    boolean consumir(UUID id, Instant agora);

    void encerrarDoUsuario(UUID usuarioId, Instant agora);

    /** Validade do último convite não encerrado de cada usuário. */
    Map<UUID, Instant> validadeDosConvites(Collection<UUID> usuarioIds);

    int apagarVencidos(Instant antesDe);
}
