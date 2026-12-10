package br.com.gestaofutebol.adversario.aplicacao;

import br.com.gestaofutebol.adversario.dominio.AcessoAoRelatorio;
import br.com.gestaofutebol.adversario.dominio.RegrasDeAcessoAoRelatorio;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import java.util.Set;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** O gestor decide quais outros perfis leem o relatório do adversário (T028). */
@Service
public class AcessoAoRelatorioServico {

    private final RegrasDeAcessoAoRelatorio regras;
    private final ContextoDeClube contexto;

    AcessoAoRelatorioServico(RegrasDeAcessoAoRelatorio regras, ContextoDeClube contexto) {
        this.regras = regras;
        this.contexto = contexto;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('GESTOR')")
    public AcessoAoRelatorio obter() {
        return regras.doClube(contexto.clubeAtual()).orElse(AcessoAoRelatorio.PADRAO);
    }

    /** @throws IllegalArgumentException se tentar liberar um perfil que já lê sempre */
    @Transactional
    @PreAuthorize("hasRole('GESTOR')")
    public AcessoAoRelatorio alterar(Set<Perfil> perfisLiberados, UUID gestor) {
        var acesso = new AcessoAoRelatorio(perfisLiberados);
        regras.salvar(contexto.clubeAtual(), acesso, gestor);
        return acesso;
    }
}
