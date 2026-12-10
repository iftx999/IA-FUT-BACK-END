package br.com.gestaofutebol.identidade.dominio;

import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Porta de persistência de usuários. As consultas comuns filtram pelo clube (além da RLS do banco).
 */
public interface Usuarios {

    Optional<Usuario> porId(UUID clubeId, UUID id);

    /** Usuários do clube com os ids informados (inclusive inativos), sem ordem definida. */
    List<Usuario> porIds(UUID clubeId, Collection<UUID> ids);

    /** Usuários ativos do clube com algum dos perfis (destinatários de alertas). */
    List<Usuario> ativosComPerfis(UUID clubeId, Collection<Perfil> perfis);

    /**
     * Gestores ativos do clube, travados até o fim da transação: quem muda usuários passa por aqui, um por
     * vez, para o clube nunca ficar sem gestor.
     */
    List<Usuario> gestoresAtivosComTrava(UUID clubeId);

    Pagina<Usuario> listar(UUID clubeId, PedidoPagina pedido);

    /** Grava no clube do contexto atual; a RLS recusa usuário de outro clube. */
    Usuario salvar(Usuario usuario);

    /**
     * Busca por e-mail (normalizado) ignorando o isolamento por clube. Uso exclusivo da autenticação,
     * que acontece antes de existir um clube no contexto.
     */
    Optional<Usuario> paraAutenticacaoPorEmail(String email);

    /** Busca por id ignorando o isolamento por clube. Uso exclusivo da renovação de sessão. */
    Optional<Usuario> paraAutenticacaoPorId(UUID id);
}
