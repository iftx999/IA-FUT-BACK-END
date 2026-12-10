package br.com.gestaofutebol.adversario.aplicacao;

import br.com.gestaofutebol.adversario.dominio.AcessoAoRelatorio;
import br.com.gestaofutebol.adversario.dominio.RegrasDeAcessoAoRelatorio;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Quem lê o relatório, pela regra do clube (T028). Usado em {@code @PreAuthorize}: {@code
 * @permissaoDoRelatorio.podeLer(authentication)}.
 */
@Component("permissaoDoRelatorio")
public class PermissaoDoRelatorio {

    private static final String PREFIXO = "ROLE_";

    private final RegrasDeAcessoAoRelatorio regras;
    private final ContextoDeClube contexto;
    private final TransactionTemplate transacao;

    PermissaoDoRelatorio(
            RegrasDeAcessoAoRelatorio regras, ContextoDeClube contexto, PlatformTransactionManager transacoes) {
        this.regras = regras;
        this.contexto = contexto;
        this.transacao = new TransactionTemplate(transacoes);
    }

    public boolean podeLer(Authentication autenticacao) {
        return perfilDe(autenticacao).map(p -> acesso().permite(p)).orElse(false);
    }

    public AcessoAoRelatorio acesso() {
        var clubeId = contexto.clubeAtual();
        return transacao.execute(s -> regras.doClube(clubeId).orElse(AcessoAoRelatorio.PADRAO));
    }

    private static Optional<Perfil> perfilDe(Authentication autenticacao) {
        if (autenticacao == null || !autenticacao.isAuthenticated()) {
            return Optional.empty();
        }
        for (GrantedAuthority a : autenticacao.getAuthorities()) {
            String nome = a.getAuthority();
            if (nome != null && nome.startsWith(PREFIXO)) {
                try {
                    return Optional.of(Perfil.valueOf(nome.substring(PREFIXO.length())));
                } catch (IllegalArgumentException e) {
                    // outra autoridade que não é perfil
                }
            }
        }
        return Optional.empty();
    }
}
