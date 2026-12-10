package br.com.gestaofutebol.identidade.aplicacao;

import br.com.gestaofutebol.identidade.dominio.CodificadorDeSenha;
import br.com.gestaofutebol.identidade.dominio.EmissorDeTokenAcesso;
import br.com.gestaofutebol.identidade.dominio.TokenRenovacao;
import br.com.gestaofutebol.identidade.dominio.TokensRenovacao;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.identidade.dominio.Usuarios;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Casos de uso de login, renovação de sessão e saída. */
@Service
public class AutenticacaoServico {

    private final Usuarios usuarios;
    private final TokensRenovacao tokens;
    private final CodificadorDeSenha codificador;
    private final EmissorDeTokenAcesso emissor;
    private final PoliticaDeSessao politica;
    private final ControleDeTentativas tentativas;
    private final Clock relogio;

    public AutenticacaoServico(
            Usuarios usuarios,
            TokensRenovacao tokens,
            CodificadorDeSenha codificador,
            EmissorDeTokenAcesso emissor,
            PoliticaDeSessao politica,
            ControleDeTentativas tentativas,
            Clock relogio) {
        this.usuarios = usuarios;
        this.tokens = tokens;
        this.codificador = codificador;
        this.emissor = emissor;
        this.politica = politica;
        this.tentativas = tentativas;
        this.relogio = relogio;
    }

    /**
     * Login. Cada recusa conta para o limite do e-mail digitado, exista ou não.
     *
     * @throws MuitasTentativasException se o e-mail passou do limite, mesmo com a senha certa
     */
    @Transactional(noRollbackFor = CredenciaisInvalidasException.class)
    public SessaoEmitida entrar(String email, String senha) {
        tentativas.conferirSenha(email);
        Optional<Usuario> encontrado = usuarios.paraAutenticacaoPorEmail(Usuario.normalizarEmail(email));
        if (encontrado.isEmpty()) {
            codificador.simularVerificacao(senha);
            tentativas.senhaErrada(email);
            throw new CredenciaisInvalidasException();
        }
        Usuario usuario = encontrado.get();
        boolean senhaConfere = codificador.confere(senha, usuario.senhaHash());
        if (!senhaConfere || !usuario.ativo()) {
            tentativas.senhaErrada(email);
            throw new CredenciaisInvalidasException();
        }
        tentativas.senhaCerta(email);
        return emitirSessao(usuario, relogio.instant());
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
        return emitirSessao(usuario, agora);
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

    private SessaoEmitida emitirSessao(Usuario usuario, Instant agora) {
        String valorBruto = TokenRenovacao.gerarValorBruto();
        TokenRenovacao renovacao =
                TokenRenovacao.novo(usuario.id(), valorBruto, agora.plus(politica.duracaoRenovacao()));
        tokens.salvar(renovacao);
        return new SessaoEmitida(agora, emissor.emitir(usuario, agora), valorBruto, renovacao.expiraEm());
    }
}
