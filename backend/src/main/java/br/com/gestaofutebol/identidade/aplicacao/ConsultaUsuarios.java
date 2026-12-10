package br.com.gestaofutebol.identidade.aplicacao;

import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.identidade.dominio.Usuarios;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Consultas de usuários, sempre restritas ao clube do contexto. */
@Service
@Transactional(readOnly = true)
public class ConsultaUsuarios {

    private final Usuarios usuarios;
    private final ContextoDeClube contexto;

    public ConsultaUsuarios(Usuarios usuarios, ContextoDeClube contexto) {
        this.usuarios = usuarios;
        this.contexto = contexto;
    }

    public Usuario porId(UUID id) {
        return usuarios.porId(contexto.clubeAtual(), id)
                .filter(Usuario::ativo)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário"));
    }

    /** Nomes para exibição (ex.: trilha de auditoria), inclusive de usuários já inativos. */
    public Map<UUID, String> nomes(Collection<UUID> ids) {
        return usuarios.porIds(contexto.clubeAtual(), ids).stream()
                .collect(Collectors.toMap(Usuario::id, Usuario::nome));
    }

    public Pagina<Usuario> listar(PedidoPagina pedido) {
        return usuarios.listar(contexto.clubeAtual(), pedido);
    }
}
