package br.com.gestaofutebol.identidade.aplicacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.identidade.dominio.CodificadorDeSenha;
import br.com.gestaofutebol.identidade.dominio.EmissorDeTokenAcesso;
import br.com.gestaofutebol.identidade.dominio.LimiteDeTentativas;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.SegundosFatores;
import br.com.gestaofutebol.identidade.dominio.TentativasDeAcesso;
import br.com.gestaofutebol.identidade.dominio.TokenAcesso;
import br.com.gestaofutebol.identidade.dominio.TokenRenovacao;
import br.com.gestaofutebol.identidade.dominio.TokensRenovacao;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.identidade.dominio.Usuarios;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class AutenticacaoServicoTest {

    private static final UUID CLUBE = UUID.randomUUID();
    private static final Instant AGORA = Instant.parse("2026-01-10T12:00:00Z");
    private static final PoliticaDeSessao POLITICA = new PoliticaDeSessao(Duration.ofMinutes(15), Duration.ofDays(7));

    private final UsuariosEmMemoria usuarios = new UsuariosEmMemoria();
    private final TokensEmMemoria tokens = new TokensEmMemoria();
    private final CodificadorFalso codificador = new CodificadorFalso();
    private final TentativasEmMemoria tentativas = new TentativasEmMemoria();
    private final SegundoFatorServico segundoFator = mock(SegundoFatorServico.class);
    private Usuario ana;

    @BeforeEach
    void preparar() {
        ana = usuarios.salvar(
                Usuario.novo(CLUBE, "Ana", "ana@clube.com", codificador.codificar("certa"), Perfil.MEDICO));
    }

    private AutenticacaoServico servico(Instant agora) {
        EmissorDeTokenAcesso emissor = (u, restrita, instante) ->
                new TokenAcesso("jwt-" + u.id() + "-" + u.perfil(), instante.plus(POLITICA.duracaoAcesso()));
        Clock relogio = Clock.fixed(agora, ZoneOffset.UTC);
        LimiteDeTentativas limite = new LimiteDeTentativas(3, Duration.ofMinutes(15));
        var politicaDeAcesso =
                new PoliticaDeAcesso(Duration.ofDays(3), Duration.ofHours(1), limite, limite, limite, limite);
        var emissao = new EmissaoDeSessao(
                tokens,
                emissor,
                POLITICA,
                mock(SegundosFatores.class),
                new PoliticaDoSegundoFator(false, Set.of(), "Teste"));
        return new AutenticacaoServico(
                usuarios,
                tokens,
                codificador,
                emissao,
                new ControleDeTentativas(tentativas, politicaDeAcesso, relogio),
                segundoFator,
                new TransactionTemplate(mock(PlatformTransactionManager.class)),
                relogio);
    }

    @Test
    void loginValidoEmiteAcessoERenovacao() {
        SessaoEmitida sessao = servico(AGORA).entrar(" ANA@clube.com ", "certa", null);

        assertThat(sessao.tokenAcesso().valor()).contains(ana.id().toString(), "MEDICO");
        assertThat(sessao.tokenAcesso().expiraEm()).isEqualTo(AGORA.plus(Duration.ofMinutes(15)));
        assertThat(sessao.renovacaoExpiraEm()).isEqualTo(AGORA.plus(Duration.ofDays(7)));
        assertThat(tokens.porHash(TokenRenovacao.hashDe(sessao.tokenRenovacao())))
                .isPresent();
    }

    @Test
    void senhaErradaEmailInexistenteEUsuarioInativoFalhamDoMesmoJeito() {
        usuarios.salvar(
                Usuario.novo(CLUBE, "Inativo", "inativo@clube.com", codificador.codificar("certa"), Perfil.GESTOR)
                        .desativado());
        AutenticacaoServico s = servico(AGORA);

        var senhaErrada = capturar(() -> s.entrar("ana@clube.com", "errada", null));
        var emailInexistente = capturar(() -> s.entrar("ninguem@clube.com", "certa", null));
        var inativo = capturar(() -> s.entrar("inativo@clube.com", "certa", null));

        assertThat(List.of(senhaErrada, emailInexistente, inativo))
                .allSatisfy(e -> assertThat(e)
                        .isInstanceOf(CredenciaisInvalidasException.class)
                        .hasMessage("E-mail ou senha inválidos."));
        assertThat(codificador.simulacoes)
                .as("e-mail inexistente ainda gasta o tempo de um hash")
                .isEqualTo(1);
        assertThat(tokens.todos).isEmpty();
    }

    @Test
    void excessoDeSenhaErradaBloqueiaAteASenhaCertaPassarAJanela() {
        for (int i = 0; i < 3; i++) {
            assertThatThrownBy(() -> servico(AGORA).entrar("ana@clube.com", "errada", null))
                    .isInstanceOf(CredenciaisInvalidasException.class);
        }
        assertThatThrownBy(() -> servico(AGORA.plusSeconds(60)).entrar("ANA@clube.com", "certa", null))
                .isInstanceOf(MuitasTentativasException.class)
                .hasMessage("Muitas tentativas. Tente de novo em 14 minutos.");
        assertThat(servico(AGORA.plus(Duration.ofMinutes(16)))
                        .entrar("ana@clube.com", "certa", null)
                        .tokenRenovacao())
                .isNotBlank();
    }

    @Test
    void semOSegundoFatorNaoHaSessaoNemZeraAContagem() {
        doThrow(new SegundoFatorRecusadoException(SegundoFatorRecusadoException.Motivo.EXIGIDO))
                .when(segundoFator)
                .conferirNoLogin(ana, null);
        capturar(() -> servico(AGORA).entrar("ana@clube.com", "errada", null));
        capturar(() -> servico(AGORA).entrar("ana@clube.com", "errada", null));

        assertThatThrownBy(() -> servico(AGORA).entrar("ana@clube.com", "certa", null))
                .isInstanceOf(SegundoFatorRecusadoException.class);
        assertThat(tokens.todos).isEmpty();
        assertThat(tentativas.todas).hasSize(2);

        assertThat(servico(AGORA).entrar("ana@clube.com", "certa", "123456").tokenRenovacao())
                .isNotBlank();
        assertThat(tentativas.todas).isEmpty();
    }

    @Test
    void excessoEmEmailInexistenteRespondeIgual() {
        for (int i = 0; i < 3; i++) {
            capturar(() -> servico(AGORA).entrar("ninguem@clube.com", "x", null));
        }
        assertThatThrownBy(() -> servico(AGORA).entrar("ninguem@clube.com", "x", null))
                .isInstanceOf(MuitasTentativasException.class);
    }

    @Test
    void loginCertoZeraAContagem() {
        capturar(() -> servico(AGORA).entrar("ana@clube.com", "errada", null));
        capturar(() -> servico(AGORA).entrar("ana@clube.com", "errada", null));
        servico(AGORA).entrar("ana@clube.com", "certa", null);
        capturar(() -> servico(AGORA).entrar("ana@clube.com", "errada", null));
        assertThat(servico(AGORA).entrar("ana@clube.com", "certa", null).tokenRenovacao())
                .isNotBlank();
    }

    @Test
    void renovarFazRotacaoDoToken() {
        SessaoEmitida primeira = servico(AGORA).entrar("ana@clube.com", "certa", null);
        SessaoEmitida segunda = servico(AGORA.plusSeconds(600)).renovar(primeira.tokenRenovacao());

        assertThat(segunda.tokenRenovacao()).isNotEqualTo(primeira.tokenRenovacao());
        assertThat(tokens.porHash(TokenRenovacao.hashDe(primeira.tokenRenovacao()))
                        .orElseThrow()
                        .revogado())
                .isTrue();
        assertThat(tokens.porHash(TokenRenovacao.hashDe(segunda.tokenRenovacao()))
                        .orElseThrow()
                        .revogado())
                .isFalse();
    }

    @Test
    void reusoDeTokenRevogadoDerrubaTodasAsSessoesDoUsuario() {
        SessaoEmitida primeira = servico(AGORA).entrar("ana@clube.com", "certa", null);
        SessaoEmitida segunda = servico(AGORA).renovar(primeira.tokenRenovacao());

        assertThatThrownBy(() -> servico(AGORA).renovar(primeira.tokenRenovacao()))
                .isInstanceOf(SessaoInvalidaException.class);
        assertThatThrownBy(() -> servico(AGORA).renovar(segunda.tokenRenovacao()))
                .as("a sessão legítima também é revogada")
                .isInstanceOf(SessaoInvalidaException.class);
    }

    @Test
    void tokenExpiradoAusenteOuDesconhecidoNaoRenova() {
        SessaoEmitida sessao = servico(AGORA).entrar("ana@clube.com", "certa", null);
        AutenticacaoServico depois = servico(AGORA.plus(Duration.ofDays(7)));

        assertThatThrownBy(() -> depois.renovar(sessao.tokenRenovacao())).isInstanceOf(SessaoInvalidaException.class);
        assertThatThrownBy(() -> depois.renovar(null)).isInstanceOf(SessaoInvalidaException.class);
        assertThatThrownBy(() -> depois.renovar("desconhecido")).isInstanceOf(SessaoInvalidaException.class);
    }

    @Test
    void usuarioDesativadoNaoRenova() {
        SessaoEmitida sessao = servico(AGORA).entrar("ana@clube.com", "certa", null);
        usuarios.salvar(ana.desativado());

        assertThatThrownBy(() -> servico(AGORA).renovar(sessao.tokenRenovacao()))
                .isInstanceOf(SessaoInvalidaException.class);
    }

    @Test
    void sairRevogaOTokenEEhIdempotente() {
        SessaoEmitida sessao = servico(AGORA).entrar("ana@clube.com", "certa", null);
        AutenticacaoServico s = servico(AGORA);

        s.sair(sessao.tokenRenovacao());
        s.sair(sessao.tokenRenovacao());
        s.sair(null);
        s.sair("desconhecido");

        assertThatThrownBy(() -> s.renovar(sessao.tokenRenovacao())).isInstanceOf(SessaoInvalidaException.class);
    }

    @Test
    void politicaExigeRenovacaoMaiorQueAcesso() {
        assertThatThrownBy(() -> new PoliticaDeSessao(Duration.ofHours(1), Duration.ofMinutes(30)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PoliticaDeSessao(Duration.ZERO, Duration.ofDays(1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static Throwable capturar(Runnable acao) {
        try {
            acao.run();
            return null;
        } catch (RuntimeException e) {
            return e;
        }
    }

    private static final class UsuariosEmMemoria implements Usuarios {
        private final Map<UUID, Usuario> porId = new HashMap<>();

        @Override
        public Optional<Usuario> porId(UUID clubeId, UUID id) {
            return paraAutenticacaoPorId(id).filter(u -> u.clubeId().equals(clubeId));
        }

        @Override
        public Optional<Usuario> paraAutenticacaoPorId(UUID id) {
            return Optional.ofNullable(porId.get(id));
        }

        @Override
        public Optional<Usuario> paraAutenticacaoPorEmail(String email) {
            return porId.values().stream().filter(u -> u.email().equals(email)).findFirst();
        }

        @Override
        public List<Usuario> ativosComPerfis(UUID clubeId, java.util.Collection<Perfil> perfis) {
            return porId.values().stream()
                    .filter(u -> u.clubeId().equals(clubeId) && u.ativo() && perfis.contains(u.perfil()))
                    .toList();
        }

        @Override
        public List<Usuario> porIds(UUID clubeId, java.util.Collection<UUID> ids) {
            return porId.values().stream()
                    .filter(u -> u.clubeId().equals(clubeId) && ids.contains(u.id()))
                    .toList();
        }

        @Override
        public List<Usuario> gestoresAtivosComTrava(UUID clubeId) {
            return ativosComPerfis(clubeId, List.of(Perfil.GESTOR));
        }

        @Override
        public Pagina<Usuario> listar(UUID clubeId, PedidoPagina pedido) {
            return new Pagina<>(List.copyOf(porId.values()), 0, pedido.tamanho(), porId.size());
        }

        @Override
        public Usuario salvar(Usuario usuario) {
            porId.put(usuario.id(), usuario);
            return usuario;
        }
    }

    private static final class TokensEmMemoria implements TokensRenovacao {
        private final List<TokenRenovacao> todos = new ArrayList<>();

        @Override
        public Optional<TokenRenovacao> porHash(String hash) {
            return todos.stream().filter(t -> t.hash().equals(hash)).findFirst();
        }

        @Override
        public void salvar(TokenRenovacao token) {
            if (!todos.contains(token)) {
                todos.add(token);
            }
        }

        @Override
        public void revogarTodosDoUsuario(UUID usuarioId, Instant agora) {
            todos.stream().filter(t -> t.usuarioId().equals(usuarioId)).forEach(t -> t.revogar(agora));
        }

        @Override
        public int apagarVencidos(Instant antesDe) {
            return 0;
        }
    }

    private static final class TentativasEmMemoria implements TentativasDeAcesso {
        private record Registro(Tipo tipo, String chave, Instant quando) {}

        private final List<Registro> todas = new ArrayList<>();

        @Override
        public void registrar(Tipo tipo, String chave, Instant quando) {
            todas.add(new Registro(tipo, chave, quando));
        }

        @Override
        public List<Instant> recentes(Tipo tipo, String chave, Instant desde, int maximo) {
            return todas.stream()
                    .filter(r -> r.tipo() == tipo
                            && r.chave().equals(chave)
                            && r.quando().isAfter(desde))
                    .map(Registro::quando)
                    .sorted(java.util.Comparator.reverseOrder())
                    .limit(maximo)
                    .toList();
        }

        @Override
        public void esquecer(Tipo tipo, String chave) {
            todas.removeIf(r -> r.tipo() == tipo && r.chave().equals(chave));
        }

        @Override
        public int apagarAntigas(Instant antesDe) {
            return 0;
        }
    }

    private static final class CodificadorFalso implements CodificadorDeSenha {
        private int simulacoes;

        @Override
        public String codificar(String senha) {
            return "hash:" + senha;
        }

        @Override
        public boolean confere(String senha, String hash) {
            return hash.equals("hash:" + senha);
        }

        @Override
        public void simularVerificacao(String senha) {
            simulacoes++;
        }
    }
}
