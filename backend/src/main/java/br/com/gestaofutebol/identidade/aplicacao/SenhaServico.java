package br.com.gestaofutebol.identidade.aplicacao;

import br.com.gestaofutebol.clube.dominio.Clubes;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import br.com.gestaofutebol.identidade.dominio.CodificadorDeSenha;
import br.com.gestaofutebol.identidade.dominio.EventoDeUsuario;
import br.com.gestaofutebol.identidade.dominio.EventoDeUsuario.Tipo;
import br.com.gestaofutebol.identidade.dominio.EventosDeUsuario;
import br.com.gestaofutebol.identidade.dominio.PoliticaDeSenha;
import br.com.gestaofutebol.identidade.dominio.TipoDeTokenDeSenha;
import br.com.gestaofutebol.identidade.dominio.TokenDeSenha;
import br.com.gestaofutebol.identidade.dominio.TokenRenovacao;
import br.com.gestaofutebol.identidade.dominio.TokensDeSenha;
import br.com.gestaofutebol.identidade.dominio.TokensRenovacao;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.identidade.dominio.Usuarios;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** A própria pessoa cuidando da senha: definir pelo link, recuperar e trocar. */
@Service
public class SenhaServico {

    private static final Logger LOG = LoggerFactory.getLogger(SenhaServico.class);

    private final Usuarios usuarios;
    private final TokensRenovacao sessoes;
    private final TokensDeSenha tokens;
    private final LinksDeSenha links;
    private final ControleDeTentativas tentativas;
    private final EventosDeUsuario eventos;
    private final CodificadorDeSenha codificador;
    private final PoliticaDeSenha politica;
    private final EmissaoDeSessao emissao;
    private final Clubes clubes;
    private final ContextoDeClube contexto;
    private final TransactionTemplate transacao;
    private final Clock relogio;

    public SenhaServico(
            Usuarios usuarios,
            TokensRenovacao sessoes,
            TokensDeSenha tokens,
            LinksDeSenha links,
            ControleDeTentativas tentativas,
            EventosDeUsuario eventos,
            CodificadorDeSenha codificador,
            PoliticaDeSenha politica,
            EmissaoDeSessao emissao,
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
        this.codificador = codificador;
        this.politica = politica;
        this.emissao = emissao;
        this.clubes = clubes;
        this.contexto = contexto;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    public record DadosDoLink(TipoDeTokenDeSenha tipo, String nome, String email, String clube) {}

    private record LinkAberto(TokenDeSenha token, Usuario usuario) {}

    public PoliticaDeSenha politica() {
        return politica;
    }

    public void exigirEmail() {
        links.exigirEmail();
    }

    /**
     * Manda o link, se houver usuário ativo com o e-mail. Roda depois da resposta: nem o conteúdo nem o tempo
     * dela dizem se o e-mail existe.
     */
    @Async
    public void enviarRecuperacao(String email) {
        String normalizado = Usuario.normalizarEmail(email);
        try {
            if (!Boolean.TRUE.equals(transacao.execute(status -> tentativas.cabeRecuperacao(normalizado)))) {
                return;
            }
            usuarios.paraAutenticacaoPorEmail(normalizado)
                    .filter(Usuario::ativo)
                    .ifPresent(usuario -> links.enviarRecuperacao(
                            usuario,
                            transacao.execute(status -> links.criar(usuario, TipoDeTokenDeSenha.RECUPERACAO))));
        } catch (RuntimeException e) {
            LOG.error(
                    "Falha ao preparar a recuperação de senha: {}", e.getClass().getSimpleName());
        }
    }

    /** Dados para a tela de definir senha. Quem tem o link já recebeu esses dados por e-mail. */
    public DadosDoLink abrirLink(String valor) {
        LinkAberto aberto = abrir(valor);
        Usuario usuario = aberto.usuario();
        String clube = contexto.executarComo(
                usuario.clubeId(),
                () -> transacao.execute(status -> clubes.porId(usuario.clubeId())
                        .orElseThrow(LinkInvalidoException::new)
                        .nome()));
        return new DadosDoLink(aberto.token().tipo(), usuario.nome(), usuario.email(), clube);
    }

    /** Define a senha pelo link, encerra as sessões abertas e libera o e-mail que estava no limite. */
    public void definirPeloLink(String valor, String senha) {
        LinkAberto aberto = abrir(valor);
        politica.conferir(senha, aberto.usuario().email());
        String hash = codificador.codificar(senha);
        UUID clubeId = aberto.usuario().clubeId();
        boolean convite = aberto.token().tipo() == TipoDeTokenDeSenha.CONVITE;
        Usuario salvo = contexto.executarComo(
                clubeId,
                () -> transacao.execute(status -> {
                    Instant agora = relogio.instant();
                    if (!tokens.consumir(aberto.token().id(), agora)) {
                        throw new LinkInvalidoException();
                    }
                    Usuario atual = usuarios.porId(clubeId, aberto.usuario().id())
                            .filter(u -> serve(aberto.token(), u))
                            .orElseThrow(LinkInvalidoException::new);
                    return gravarSenha(atual, hash, null, convite ? Tipo.CONVITE_ACEITO : Tipo.SENHA_RECUPERADA, agora);
                }));
        if (!convite) {
            links.avisarSenhaNova(salvo);
        }
    }

    /** Troca a própria senha. As sessões abertas caem, e a tela que trocou recebe uma nova. */
    public SessaoEmitida trocar(UUID usuarioId, String senhaAtual, String senhaNova) {
        UUID clubeId = contexto.clubeAtual();
        Usuario usuario = transacao.execute(status -> usuarios.porId(clubeId, usuarioId)
                .filter(Usuario::ativo)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário")));
        transacao.executeWithoutResult(status -> tentativas.conferirSenha(usuario.email()));
        if (!codificador.confere(senhaAtual, usuario.senhaHash())) {
            transacao.executeWithoutResult(status -> tentativas.senhaErrada(usuario.email()));
            throw new SenhaAtualIncorretaException();
        }
        politica.conferir(senhaNova, usuario.email());
        if (codificador.confere(senhaNova, usuario.senhaHash())) {
            throw new IllegalArgumentException("A senha nova precisa ser diferente da atual.");
        }
        String hash = codificador.codificar(senhaNova);
        SessaoEmitida sessao = transacao.execute(status -> {
            Usuario atual = usuarios.porId(clubeId, usuarioId)
                    .filter(Usuario::ativo)
                    .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário"));
            Instant agora = relogio.instant();
            return emissao.emitir(gravarSenha(atual, hash, usuarioId, Tipo.SENHA_TROCADA, agora), agora);
        });
        links.avisarSenhaNova(usuario);
        return sessao;
    }

    private Usuario gravarSenha(Usuario atual, String hash, UUID autorId, Tipo tipo, Instant agora) {
        Usuario salvo = usuarios.salvar(atual.comSenha(hash, agora));
        sessoes.revogarTodosDoUsuario(salvo.id(), agora);
        tokens.encerrarDoUsuario(salvo.id(), agora);
        tentativas.senhaCerta(salvo.email());
        eventos.registrar(EventoDeUsuario.de(salvo, autorId, tipo, agora));
        return salvo;
    }

    private LinkAberto abrir(String valor) {
        TokenDeSenha token =
                tokens.valido(TokenRenovacao.hashDe(valor), relogio.instant()).orElseThrow(LinkInvalidoException::new);
        Usuario usuario = usuarios.paraAutenticacaoPorId(token.usuarioId())
                .filter(u -> serve(token, u))
                .orElseThrow(LinkInvalidoException::new);
        return new LinkAberto(token, usuario);
    }

    private static boolean serve(TokenDeSenha token, Usuario usuario) {
        return token.tipo() == TipoDeTokenDeSenha.CONVITE ? usuario.convitePendente() : usuario.ativo();
    }
}
