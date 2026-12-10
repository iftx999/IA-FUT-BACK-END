package br.com.gestaofutebol.ingestao.aplicacao;

import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.ingestao.dominio.QuemAdicionaFontes;
import br.com.gestaofutebol.ingestao.dominio.RegrasDoCatalogo;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Quem pode adicionar fonte, pela regra do clube (T020). Usado em {@code @PreAuthorize}: {@code
 * @permissaoDoCatalogo.podeAdicionar(authentication)}.
 */
@Component("permissaoDoCatalogo")
public class PermissaoDoCatalogo {

    private static final String PREFIXO = "ROLE_";

    private final RegrasDoCatalogo regras;
    private final ContextoDeClube contexto;
    private final TransactionTemplate transacao;

    PermissaoDoCatalogo(RegrasDoCatalogo regras, ContextoDeClube contexto, TransactionTemplate transacao) {
        this.regras = regras;
        this.contexto = contexto;
        this.transacao = transacao;
    }

    public boolean podeAdicionar(Authentication autenticacao) {
        Optional<Perfil> perfil = perfilDe(autenticacao);
        if (perfil.isEmpty()) {
            return false;
        }
        return quemAdiciona().permite(perfil.get());
    }

    public QuemAdicionaFontes quemAdiciona() {
        UUID clubeId = contexto.clubeAtual();
        return transacao.execute(s -> regras.quemAdiciona(clubeId).orElse(QuemAdicionaFontes.PADRAO));
    }

    static Optional<Perfil> perfilDe(Authentication autenticacao) {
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
