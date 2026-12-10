package br.com.gestaofutebol.identidade.adaptadores.persistencia;

import br.com.gestaofutebol.identidade.dominio.TokenRenovacao;
import br.com.gestaofutebol.identidade.dominio.TokensRenovacao;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class TokensRenovacaoJpa implements TokensRenovacao {

    private final TokenRenovacaoJpaRepository repositorio;

    TokensRenovacaoJpa(TokenRenovacaoJpaRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public Optional<TokenRenovacao> porHash(String hash) {
        return repositorio.findByHash(hash).map(TokenRenovacaoEntidade::paraDominio);
    }

    @Override
    public void salvar(TokenRenovacao token) {
        repositorio
                .findById(token.id())
                .ifPresentOrElse(
                        existente -> existente.atualizarRevogacao(token.revogadoEm()),
                        () -> repositorio.save(TokenRenovacaoEntidade.de(token)));
    }

    @Override
    public void revogarTodosDoUsuario(UUID usuarioId, Instant agora) {
        repositorio.revogarTodosDoUsuario(usuarioId, agora);
    }

    @Override
    public int apagarVencidos(Instant antesDe) {
        return repositorio.apagarVencidos(antesDe);
    }
}
