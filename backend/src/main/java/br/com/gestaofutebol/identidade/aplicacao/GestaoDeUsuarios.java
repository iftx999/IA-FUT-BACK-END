package br.com.gestaofutebol.identidade.aplicacao;

import br.com.gestaofutebol.clube.dominio.Clubes;
import br.com.gestaofutebol.compartilhado.aplicacao.ConflitoException;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.identidade.dominio.CodificadorDeSenha;
import br.com.gestaofutebol.identidade.dominio.EventoDeUsuario;
import br.com.gestaofutebol.identidade.dominio.EventoDeUsuario.Tipo;
import br.com.gestaofutebol.identidade.dominio.EventosDeUsuario;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.SegundosFatores;
import br.com.gestaofutebol.identidade.dominio.SituacaoDoUsuario;
import br.com.gestaofutebol.identidade.dominio.TipoDeTokenDeSenha;
import br.com.gestaofutebol.identidade.dominio.TokenRenovacao;
import br.com.gestaofutebol.identidade.dominio.TokensDeSenha;
import br.com.gestaofutebol.identidade.dominio.TokensRenovacao;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.identidade.dominio.Usuarios;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * O gestor cuida de quem acessa o clube. Toda mudança passa pela trava dos gestores ativos e confere que o
 * autor ainda é um deles: como ninguém mexe em si mesmo, sempre sobra ao menos um gestor.
 */
@Service
public class GestaoDeUsuarios {

    static final int MAXIMO_DO_HISTORICO = 100;

    private final Usuarios usuarios;
    private final TokensRenovacao sessoes;
    private final TokensDeSenha tokens;
    private final LinksDeSenha links;
    private final ControleDeTentativas tentativas;
    private final EventosDeUsuario eventos;
    private final SegundosFatores fatores;
    private final SegundoFatorServico segundoFator;
    private final CodificadorDeSenha codificador;
    private final Clubes clubes;
    private final ContextoDeClube contexto;
    private final TransactionTemplate transacao;
    private final Clock relogio;

    public GestaoDeUsuarios(
            Usuarios usuarios,
            TokensRenovacao sessoes,
            TokensDeSenha tokens,
            LinksDeSenha links,
            ControleDeTentativas tentativas,
            EventosDeUsuario eventos,
            SegundosFatores fatores,
            SegundoFatorServico segundoFator,
            CodificadorDeSenha codificador,
            Clubes clubes,
            ContextoDeClube contexto,
            TransactionTemplate transacao,
            Clock relogio) {
        this.usuarios = usuarios;
        this.sessoes = sessoes;
        this.tokens = tokens;
        this.links = links;
        this.tentativas = tentativas;
        this.eventos = eventos;
        this.fatores = fatores;
        this.segundoFator = segundoFator;
        this.codificador = codificador;
        this.clubes = clubes;
        this.contexto = contexto;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    /**
     * @param conviteVenceEm só para quem está com convite aberto
     * @param duasEtapas se a pessoa ativou a verificação em duas etapas
     */
    public record UsuarioDoClube(Usuario usuario, Instant conviteVenceEm, boolean duasEtapas) {}

    /** @param emailEnviado falso quando o usuário foi salvo, mas o servidor de e-mail recusou o convite */
    public record Convite(UsuarioDoClube usuario, boolean emailEnviado) {}

    public record ItemDoHistorico(EventoDeUsuario evento, String autor) {}

    private record ConviteCriado(Usuario usuario, LinksDeSenha.Link link, String clube) {}

    @Transactional(readOnly = true)
    public Pagina<UsuarioDoClube> listar(PedidoPagina pedido) {
        Pagina<Usuario> pagina = usuarios.listar(contexto.clubeAtual(), pedido);
        Map<UUID, Instant> validades = tokens.validadeDosConvites(pagina.itens().stream()
                .filter(Usuario::convitePendente)
                .map(Usuario::id)
                .toList());
        Set<UUID> comDuasEtapas =
                fatores.ativos(pagina.itens().stream().map(Usuario::id).toList());
        return new Pagina<>(
                pagina.itens().stream()
                        .map(u -> new UsuarioDoClube(u, validades.get(u.id()), comDuasEtapas.contains(u.id())))
                        .toList(),
                pagina.pagina(),
                pagina.tamanho(),
                pagina.total());
    }

    @Transactional(readOnly = true)
    public UsuarioDoClube porId(UUID id) {
        return comValidade(existente(id));
    }

    @Transactional(readOnly = true)
    public List<ItemDoHistorico> historico(UUID id) {
        Usuario usuario = existente(id);
        List<EventoDeUsuario> lista = eventos.doUsuario(usuario.clubeId(), id, MAXIMO_DO_HISTORICO);
        Map<UUID, String> nomes = usuarios
                .porIds(
                        usuario.clubeId(),
                        lista.stream()
                                .map(EventoDeUsuario::autorId)
                                .filter(Objects::nonNull)
                                .collect(Collectors.toSet()))
                .stream()
                .collect(Collectors.toMap(Usuario::id, Usuario::nome));
        return lista.stream()
                .map(e -> new ItemDoHistorico(e, e.autorId() == null ? null : nomes.get(e.autorId())))
                .toList();
    }

    public Convite convidar(UUID autorId, String nome, String email, Perfil perfil) {
        links.exigirEmail();
        String senhaInutilizavel = codificador.codificar(TokenRenovacao.gerarValorBruto());
        ConviteCriado criado;
        try {
            criado = transacao.execute(status -> {
                exigirGestorAtivo(autorId);
                Usuario novo = Usuario.convidado(contexto.clubeAtual(), nome, email, senhaInutilizavel, perfil);
                if (usuarios.paraAutenticacaoPorEmail(novo.email()).isPresent()) {
                    throw emailEmUso();
                }
                tentativas.contarConvite(novo.email());
                return gravarConvite(novo, autorId, nomeDoClube());
            });
        } catch (DataIntegrityViolationException e) {
            if (!violou(e, "uq_usuario_email")) {
                throw e;
            }
            // Dois convites simultâneos para o mesmo e-mail.
            throw emailEmUso();
        }
        return enviar(criado);
    }

    private ConviteCriado gravarConvite(Usuario novo, UUID autorId, String clube) {
        Usuario salvo = usuarios.salvar(novo);
        eventos.registrar(EventoDeUsuario.de(salvo, autorId, Tipo.CONVIDADO, relogio.instant())
                .comPerfis(null, salvo.perfil()));
        return new ConviteCriado(salvo, links.criar(salvo, TipoDeTokenDeSenha.CONVITE), clube);
    }

    public Convite reenviarConvite(UUID autorId, UUID id) {
        links.exigirEmail();
        return enviar(transacao.execute(status -> {
            exigirGestorAtivo(autorId);
            Usuario usuario = existente(id);
            if (!usuario.convitePendente()) {
                throw new ConflitoException("Esta pessoa não tem convite em aberto.");
            }
            return novoConvite(usuario, autorId, Tipo.CONVITE_REENVIADO);
        }));
    }

    @Transactional
    public UsuarioDoClube atualizar(UUID autorId, UUID id, String nome, Perfil perfil) {
        exigirGestorAtivo(autorId);
        Usuario antes = existente(id);
        if (id.equals(autorId) && perfil != antes.perfil()) {
            throw new ConflitoException("Você não pode mudar o próprio perfil. Peça a outro gestor.");
        }
        Usuario depois = usuarios.salvar(antes.comDados(nome, perfil));
        Instant agora = relogio.instant();
        if (!depois.nome().equals(antes.nome())) {
            eventos.registrar(EventoDeUsuario.de(depois, autorId, Tipo.NOME_ALTERADO, agora));
        }
        if (depois.perfil() != antes.perfil()) {
            eventos.registrar(EventoDeUsuario.de(depois, autorId, Tipo.PERFIL_ALTERADO, agora)
                    .comPerfis(antes.perfil(), depois.perfil()));
            // O perfil vai dentro do token de acesso: sem renovar, o antigo morre em poucos minutos.
            sessoes.revogarTodosDoUsuario(id, agora);
        }
        return comValidade(depois);
    }

    /** Encerra o acesso. Para quem ainda não aceitou o convite, cancela o convite. Repetir não muda nada. */
    @Transactional
    public UsuarioDoClube desativar(UUID autorId, UUID id) {
        exigirGestorAtivo(autorId);
        if (id.equals(autorId)) {
            throw new ConflitoException("Você não pode desativar o próprio acesso. Peça a outro gestor.");
        }
        Usuario antes = existente(id);
        if (antes.situacao() == SituacaoDoUsuario.INATIVO) {
            return comValidade(antes);
        }
        Instant agora = relogio.instant();
        Usuario depois = usuarios.salvar(antes.desativado());
        sessoes.revogarTodosDoUsuario(id, agora);
        tokens.encerrarDoUsuario(id, agora);
        eventos.registrar(EventoDeUsuario.de(depois, autorId, Tipo.DESATIVADO, agora));
        return comValidade(depois);
    }

    /** Devolve o acesso. Quem nunca definiu a senha recebe um convite novo. */
    public Convite reativar(UUID autorId, UUID id) {
        ConviteCriado criado = transacao.execute(status -> {
            exigirGestorAtivo(autorId);
            Usuario antes = existente(id);
            if (antes.situacao() != SituacaoDoUsuario.INATIVO) {
                throw new ConflitoException("Esta pessoa já tem acesso ou convite em aberto.");
            }
            Usuario depois = antes.reativado();
            if (depois.convitePendente()) {
                links.exigirEmail();
                return novoConvite(usuarios.salvar(depois), autorId, Tipo.REATIVADO);
            }
            Usuario salvo = usuarios.salvar(depois);
            eventos.registrar(EventoDeUsuario.de(salvo, autorId, Tipo.REATIVADO, relogio.instant()));
            return new ConviteCriado(salvo, null, null);
        });
        return enviar(criado);
    }

    /** Para quem perdeu o celular e os códigos de recuperação. A pessoa volta a entrar só com a senha. */
    public UsuarioDoClube removerDuasEtapas(UUID autorId, UUID id) {
        UsuarioDoClube depois = transacao.execute(status -> {
            exigirGestorAtivo(autorId);
            if (id.equals(autorId)) {
                throw new ConflitoException("Para desativar a sua, use Minha conta.");
            }
            Usuario usuario = existente(id);
            if (!segundoFator.remover(usuario, autorId)) {
                throw new ConflitoException("Esta pessoa não usa a verificação em duas etapas.");
            }
            return comValidade(usuario);
        });
        links.avisarDuasEtapas(depois.usuario(), false);
        return depois;
    }

    private ConviteCriado novoConvite(Usuario usuario, UUID autorId, Tipo tipo) {
        tentativas.contarConvite(usuario.email());
        eventos.registrar(EventoDeUsuario.de(usuario, autorId, tipo, relogio.instant()));
        return new ConviteCriado(usuario, links.criar(usuario, TipoDeTokenDeSenha.CONVITE), nomeDoClube());
    }

    /** Fora da transação: o e-mail só sai com tudo gravado, e servidor lento não prende o banco. */
    private Convite enviar(ConviteCriado criado) {
        Objects.requireNonNull(criado);
        boolean enviado = criado.link() != null && links.enviarConvite(criado.usuario(), criado.clube(), criado.link());
        Instant vence = criado.link() == null
                ? null
                : relogio.instant().plus(criado.link().validade());
        boolean duasEtapas = Boolean.TRUE.equals(
                transacao.execute(status -> fatores.ativo(criado.usuario().id())));
        return new Convite(new UsuarioDoClube(criado.usuario(), vence, duasEtapas), enviado);
    }

    /** O token de acesso de um gestor desativado ainda vale por minutos: aqui ele já não manda. */
    private void exigirGestorAtivo(UUID autorId) {
        boolean gestor =
                usuarios.gestoresAtivosComTrava(contexto.clubeAtual()).stream().anyMatch(u -> u.id().equals(autorId));
        if (!gestor) {
            throw new AccessDeniedException("autor não é gestor ativo");
        }
    }

    private Usuario existente(UUID id) {
        return usuarios.porId(contexto.clubeAtual(), id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário"));
    }

    private UsuarioDoClube comValidade(Usuario usuario) {
        return new UsuarioDoClube(
                usuario,
                usuario.convitePendente()
                        ? tokens.validadeDosConvites(List.of(usuario.id())).get(usuario.id())
                        : null,
                fatores.ativo(usuario.id()));
    }

    private String nomeDoClube() {
        return clubes.porId(contexto.clubeAtual())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Clube"))
                .nome();
    }

    static boolean violou(DataIntegrityViolationException e, String restricao) {
        return String.valueOf(e.getMostSpecificCause().getMessage()).contains(restricao);
    }

    static ConflitoException emailEmUso() {
        return new ConflitoException("Este e-mail já tem cadastro no sistema.");
    }
}
