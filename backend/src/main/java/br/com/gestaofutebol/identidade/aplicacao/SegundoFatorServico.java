package br.com.gestaofutebol.identidade.aplicacao;

import br.com.gestaofutebol.compartilhado.aplicacao.ConflitoException;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import br.com.gestaofutebol.identidade.dominio.CodificadorDeSenha;
import br.com.gestaofutebol.identidade.dominio.CodigoDeRecuperacao;
import br.com.gestaofutebol.identidade.dominio.CodigoTemporario;
import br.com.gestaofutebol.identidade.dominio.EventoDeUsuario;
import br.com.gestaofutebol.identidade.dominio.EventoDeUsuario.Tipo;
import br.com.gestaofutebol.identidade.dominio.EventosDeUsuario;
import br.com.gestaofutebol.identidade.dominio.SegundoFator;
import br.com.gestaofutebol.identidade.dominio.SegundosFatores;
import br.com.gestaofutebol.identidade.dominio.TokensRenovacao;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.identidade.dominio.Usuarios;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.OptionalLong;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Verificação em duas etapas (T041, ADR 0019): a própria pessoa ativa, renova os códigos e desativa, e o
 * login confere. Tentativa errada é gravada à parte, para a recusa não desfazer a contagem.
 */
@Service
public class SegundoFatorServico {

    private final Usuarios usuarios;
    private final SegundosFatores fatores;
    private final TokensRenovacao sessoes;
    private final EmissaoDeSessao emissao;
    private final ControleDeTentativas tentativas;
    private final EventosDeUsuario eventos;
    private final CodificadorDeSenha codificador;
    private final LinksDeSenha avisos;
    private final PoliticaDoSegundoFator politica;
    private final ContextoDeClube contexto;
    private final TransactionTemplate transacao;
    private final Clock relogio;

    public SegundoFatorServico(
            Usuarios usuarios,
            SegundosFatores fatores,
            TokensRenovacao sessoes,
            EmissaoDeSessao emissao,
            ControleDeTentativas tentativas,
            EventosDeUsuario eventos,
            CodificadorDeSenha codificador,
            LinksDeSenha avisos,
            PoliticaDoSegundoFator politica,
            ContextoDeClube contexto,
            TransactionTemplate transacao,
            Clock relogio) {
        this.usuarios = usuarios;
        this.fatores = fatores;
        this.sessoes = sessoes;
        this.emissao = emissao;
        this.tentativas = tentativas;
        this.eventos = eventos;
        this.codificador = codificador;
        this.avisos = avisos;
        this.politica = politica;
        this.contexto = contexto;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    /** @param ativadoEm nulo se não está ativa */
    public record Estado(boolean disponivel, boolean obrigatorio, Instant ativadoEm, int codigosRestantes) {}

    /** Segredo para o aplicativo, digitado ou pelo endereço do QR code. Só aparece aqui. */
    public record Inicio(String segredo, String endereco) {

        @Override
        public String toString() {
            return "Inicio[***]";
        }
    }

    public record Ativacao(List<String> codigos, SessaoEmitida sessao) {

        @Override
        public String toString() {
            return "Ativacao[***]";
        }
    }

    public Estado estado(UUID usuarioId) {
        return transacao.execute(status -> {
            Usuario usuario = proprio(usuarioId);
            boolean obrigatorio = politica.obriga(usuario.perfil());
            Instant ativadoEm = politica.disponivel()
                    ? fatores.doUsuario(usuarioId).map(SegundoFator::ativadoEm).orElse(null)
                    : null;
            return new Estado(
                    politica.disponivel(),
                    obrigatorio,
                    ativadoEm,
                    ativadoEm == null ? 0 : fatores.codigosRestantes(usuarioId));
        });
    }

    /** Pede a senha: uma sessão esquecida aberta não pode trancar a conta do dono. */
    public Inicio iniciar(UUID usuarioId, String senha) {
        exigirDisponivel();
        Usuario usuario = transacao.execute(status -> {
            Usuario encontrado = proprio(usuarioId);
            tentativas.conferirSenha(encontrado.email());
            return encontrado;
        });
        if (!codificador.confere(senha, usuario.senhaHash())) {
            transacao.executeWithoutResult(status -> tentativas.senhaErrada(usuario.email()));
            throw new SenhaAtualIncorretaException();
        }
        String segredo = CodigoTemporario.novoSegredo();
        transacao.executeWithoutResult(status -> {
            if (fatores.ativo(usuarioId)) {
                throw jaAtiva();
            }
            fatores.iniciar(usuarioId, segredo, relogio.instant());
        });
        return new Inicio(segredo, endereco(usuario.email(), segredo));
    }

    /** Confirma que o aplicativo funciona, encerra as outras sessões e devolve uma nova para esta tela. */
    public Ativacao ativar(UUID usuarioId, String codigo) {
        exigirDisponivel();
        Usuario usuario = transacao.execute(status -> {
            Usuario encontrado = proprio(usuarioId);
            tentativas.conferirCodigo(encontrado.email());
            return encontrado;
        });
        Instant agora = relogio.instant();
        SegundoFator fator = transacao.execute(status -> fatores.doUsuario(usuarioId)
                .orElseThrow(() -> new ConflitoException("Comece de novo: leia o QR code antes de digitar o código.")));
        if (fator.ativo()) {
            throw jaAtiva();
        }
        OptionalLong passo = CodigoTemporario.passoDe(fator.segredo(), CodigoDeRecuperacao.normalizar(codigo), agora);
        if (passo.isEmpty()) {
            transacao.executeWithoutResult(status -> tentativas.codigoErrado(usuario.email()));
            throw new CodigoIncorretoException();
        }
        Ativacao ativacao = transacao.execute(status -> {
            if (!fatores.ativar(usuarioId, passo.getAsLong(), agora)) {
                throw jaAtiva();
            }
            List<String> codigos = CodigoDeRecuperacao.novos();
            fatores.trocarCodigos(usuarioId, codigos);
            tentativas.codigoCerto(usuario.email());
            sessoes.revogarTodosDoUsuario(usuarioId, agora);
            eventos.registrar(EventoDeUsuario.de(usuario, usuarioId, Tipo.DUAS_ETAPAS_ATIVADAS, agora));
            return new Ativacao(codigos, emissao.emitir(usuario, agora));
        });
        avisos.avisarDuasEtapas(usuario, true);
        return ativacao;
    }

    /** Códigos de recuperação novos; os anteriores deixam de valer. */
    public List<String> renovarCodigos(UUID usuarioId, String codigo) {
        Usuario usuario = comCodigo(usuarioId, codigo);
        return transacao.execute(status -> {
            List<String> codigos = CodigoDeRecuperacao.novos();
            fatores.trocarCodigos(usuarioId, codigos);
            eventos.registrar(
                    EventoDeUsuario.de(usuario, usuarioId, Tipo.CODIGOS_DE_RECUPERACAO_NOVOS, relogio.instant()));
            return codigos;
        });
    }

    public void desativar(UUID usuarioId, String codigo) {
        Usuario alvo = transacao.execute(status -> proprio(usuarioId));
        if (politica.obriga(alvo.perfil())) {
            throw new ConflitoException("O seu perfil precisa da verificação em duas etapas.");
        }
        Usuario usuario = comCodigo(usuarioId, codigo);
        transacao.executeWithoutResult(status -> {
            fatores.remover(usuarioId);
            eventos.registrar(EventoDeUsuario.de(usuario, usuarioId, Tipo.DUAS_ETAPAS_DESATIVADAS, relogio.instant()));
        });
        avisos.avisarDuasEtapas(usuario, false);
    }

    /**
     * Segunda etapa do login, depois da senha certa. Sem verificação ativa, não faz nada.
     *
     * @throws SegundoFatorRecusadoException se falta o código ou ele não confere
     * @throws MuitasTentativasException se passou do limite de códigos errados
     */
    public void conferirNoLogin(Usuario usuario, String codigo) {
        // Sem a chave, quem tem a verificação ativa não entra só com a senha.
        if (!Boolean.TRUE.equals(transacao.execute(status -> fatores.ativo(usuario.id())))) {
            return;
        }
        exigirDisponivel();
        if (codigo == null || codigo.isBlank()) {
            throw new SegundoFatorRecusadoException(SegundoFatorRecusadoException.Motivo.EXIGIDO);
        }
        boolean certo = contexto.executarComo(usuario.clubeId(), () -> conferir(usuario, codigo));
        if (!certo) {
            throw new SegundoFatorRecusadoException(SegundoFatorRecusadoException.Motivo.INCORRETO);
        }
    }

    /**
     * Para quem perdeu o celular e os códigos. Usado pelo gestor, dentro da transação dele, e pelo comando de
     * terminal.
     *
     * @param autorId nulo quando foi a plataforma
     * @return falso se a pessoa não tinha a verificação ativa
     */
    boolean remover(Usuario usuario, UUID autorId) {
        if (!fatores.remover(usuario.id())) {
            return false;
        }
        Instant agora = relogio.instant();
        sessoes.revogarTodosDoUsuario(usuario.id(), agora);
        tentativas.codigoCerto(usuario.email());
        eventos.registrar(EventoDeUsuario.de(usuario, autorId, Tipo.DUAS_ETAPAS_REMOVIDAS, agora));
        return true;
    }

    /** Pelo terminal do servidor (ADR 0019), para o gestor único que ficou sem celular e sem códigos. */
    public boolean removerPeloTerminal(String email) {
        Usuario usuario = transacao
                .execute(status -> usuarios.paraAutenticacaoPorEmail(Usuario.normalizarEmail(email)))
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário"));
        boolean removida =
                contexto.executarComo(usuario.clubeId(), () -> transacao.execute(status -> remover(usuario, null)));
        if (removida) {
            avisos.avisarDuasEtapas(usuario, false);
        }
        return removida;
    }

    private Usuario comCodigo(UUID usuarioId, String codigo) {
        exigirDisponivel();
        Usuario usuario = transacao.execute(status -> {
            if (!fatores.ativo(usuarioId)) {
                throw new ConflitoException("A verificação em duas etapas não está ativa.");
            }
            return proprio(usuarioId);
        });
        if (!conferir(usuario, codigo)) {
            throw new CodigoIncorretoException();
        }
        return usuario;
    }

    /** Gasta o código certo ou conta a tentativa errada. */
    private boolean conferir(Usuario usuario, String codigo) {
        return Boolean.TRUE.equals(transacao.execute(status -> {
            tentativas.conferirCodigo(usuario.email());
            Instant agora = relogio.instant();
            String digitado = CodigoDeRecuperacao.normalizar(codigo);
            if (usarTemporario(usuario.id(), digitado, agora)) {
                tentativas.codigoCerto(usuario.email());
                return true;
            }
            if (fatores.usarCodigo(usuario.id(), digitado, agora)) {
                tentativas.codigoCerto(usuario.email());
                eventos.registrar(EventoDeUsuario.de(usuario, usuario.id(), Tipo.CODIGO_DE_RECUPERACAO_USADO, agora));
                return true;
            }
            tentativas.codigoErrado(usuario.email());
            return false;
        }));
    }

    private boolean usarTemporario(UUID usuarioId, String codigo, Instant agora) {
        OptionalLong passo = fatores.doUsuario(usuarioId)
                .map(f -> CodigoTemporario.passoDe(f.segredo(), codigo, agora))
                .orElse(OptionalLong.empty());
        return passo.isPresent() && fatores.usarPasso(usuarioId, passo.getAsLong());
    }

    private Usuario proprio(UUID usuarioId) {
        return usuarios.porId(contexto.clubeAtual(), usuarioId)
                .filter(Usuario::ativo)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário"));
    }

    private void exigirDisponivel() {
        if (!politica.disponivel()) {
            throw new SegundoFatorIndisponivelException();
        }
    }

    private String endereco(String email, String segredo) {
        String emissor = codificar(politica.emissor());
        return "otpauth://totp/%s:%s?secret=%s&issuer=%s&algorithm=SHA1&digits=6&period=%d"
                .formatted(emissor, codificar(email), segredo, emissor, CodigoTemporario.SEGUNDOS);
    }

    private static String codificar(String texto) {
        return URLEncoder.encode(texto, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static ConflitoException jaAtiva() {
        return new ConflitoException("A verificação em duas etapas já está ativa.");
    }
}
