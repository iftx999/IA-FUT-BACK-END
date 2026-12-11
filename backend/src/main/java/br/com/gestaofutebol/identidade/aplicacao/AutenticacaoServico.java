package br.com.gestaofutebol.identidade.aplicacao;

import br.com.gestaofutebol.identidade.dominio.CodificadorDeSenha;
import br.com.gestaofutebol.identidade.dominio.TokenRenovacao;
import br.com.gestaofutebol.identidade.dominio.TokensRenovacao;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.identidade.dominio.Usuarios;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** Casos de uso de login, renovação de sessão e saída. */
@Service
public class AutenticacaoServico {

    private final Usuarios usuarios;
    private final TokensRenovacao tokens;
    private final CodificadorDeSenha codificador;
    private final EmissaoDeSessao emissao;
    private final ControleDeTentativas tentativas;
    private final SegundoFatorServico segundoFator;
    private final TransactionTemplate transacao;
    private final Clock relogio;

    public AutenticacaoServico(
            Usuarios usuarios,
            TokensRenovacao tokens,
            CodificadorDeSenha codificador,
            EmissaoDeSessao emissao,
            ControleDeTentativas tentativas,
            SegundoFatorServico segundoFator,
            TransactionTemplate transacao,
            Clock relogio) {
        this.usuarios = usuarios;
        this.tokens = tokens;
        this.codificador = codificador;
        this.emissao = emissao;
        this.tentativas = tentativas;
        this.segundoFator = segundoFator;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    /**
     * Login. Cada recusa conta para o limite do e-mail digitado, exista ou não.
     *
     * @param codigo da verificação em duas etapas; só é pedido a quem acertou a senha e a ativou
     * @throws MuitasTentativasException se o e-mail passou do limite, mesmo com a senha certa
     */
    public SessaoEmitida entrar(String email, String senha, String codigo) {
        // A recusa sai como retorno, e não exceção, para a tentativa ficar gravada.
        Usuario usuario = transacao
                .execute(status -> comSenhaCerta(email, senha))
                .orElseThrow(CredenciaisInvalidasException::new);
        segundoFator.conferirNoLogin(usuario, codigo);
        return transacao.execute(status -> {
            tentativas.senhaCerta(email);
            return emissao.emitir(usuario, relogio.instant());
        });
    }

    private Optional<Usuario> comSenhaCerta(String email, String senha) {
        tentativas.conferirSenha(email);
        Optional<Usuario> encontrado = usuarios.paraAutenticacaoPorEmail(Usuario.normalizarEmail(email));
        if (encontrado.isEmpty()) {
            codificador.simularVerificacao(senha);
            tentativas.senhaErrada(email);
            return Optional.empty();
        }
        Usuario usuario = encontrado.get();
        boolean senhaConfere = codificador.confere(senha, usuario.senhaHash());
        if (!senhaConfere || !usuario.ativo()) {
            tentativas.senhaErrada(email);
            return Optional.empty();
        }
        return encontrado;
    }

    /**
     * Troca um token de renovação válido por uma sessão nova (rotação). Se um token já revogado for
     * reapresentado, é sinal de vazamento: todas as sessões do usuário são revogadas.
     */
    @Transactional(noRollbackFor = SessaoInvalidaException.class)
    public SessaoEmitida renovar(String tokenRenovacao) {
        if (tokenRenovacao == null || tokenRenovacao.isBlank()) {
            throw new SessaoInvalidaException();
        }
        Instant agora = relogio.instant();
        TokenRenovacao token =
                tokens.porHash(TokenRenovacao.hashDe(tokenRenovacao)).orElseThrow(SessaoInvalidaException::new);
        if (token.revogado()) {
            tokens.revogarTodosDoUsuario(token.usuarioId(), agora);
            throw new SessaoInvalidaException();
        }
        if (token.expirado(agora)) {
            throw new SessaoInvalidaException();
        }
        Usuario usuario = usuarios.paraAutenticacaoPorId(token.usuarioId())
                .filter(Usuario::ativo)
                .orElseThrow(SessaoInvalidaException::new);
        token.revogar(agora);
        tokens.salvar(token);
        return emissao.emitir(usuario, agora);
    }

    /** Revoga o token de renovação informado. Idempotente: token ausente ou desconhecido é ignorado. */
    @Transactional
    public void sair(String tokenRenovacao) {
        if (tokenRenovacao == null || tokenRenovacao.isBlank()) {
            return;
        }
        tokens.porHash(TokenRenovacao.hashDe(tokenRenovacao)).ifPresent(token -> {
            token.revogar(relogio.instant());
            tokens.salvar(token);
        });
    }
}
