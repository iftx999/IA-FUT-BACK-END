package br.com.gestaofutebol.identidade.aplicacao;

import br.com.gestaofutebol.clube.aplicacao.ProvisionamentoDeClube;
import br.com.gestaofutebol.clube.dominio.Serie;
import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.clube.dominio.Times;
import br.com.gestaofutebol.compartilhado.aplicacao.ConflitoException;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.compartilhado.dominio.TextoDeBusca;
import br.com.gestaofutebol.identidade.dominio.CodificadorDeSenha;
import br.com.gestaofutebol.identidade.dominio.EventoDeUsuario;
import br.com.gestaofutebol.identidade.dominio.EventosDeUsuario;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.TipoDeTokenDeSenha;
import br.com.gestaofutebol.identidade.dominio.TokenRenovacao;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.identidade.dominio.Usuarios;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Cria um clube e convida o primeiro gestor, tudo ou nada (T038). Só o comando de terminal chama: nenhum
 * endpoint cria clube.
 */
@Service
public class CadastroDeClube {

    private static final int SUGESTOES = 5;

    private final ProvisionamentoDeClube provisionamento;
    private final Times times;
    private final Usuarios usuarios;
    private final LinksDeSenha links;
    private final EventosDeUsuario eventos;
    private final CodificadorDeSenha codificador;
    private final ContextoDeClube contexto;
    private final TransactionTemplate transacao;
    private final Clock relogio;

    public CadastroDeClube(
            ProvisionamentoDeClube provisionamento,
            Times times,
            Usuarios usuarios,
            LinksDeSenha links,
            EventosDeUsuario eventos,
            CodificadorDeSenha codificador,
            ContextoDeClube contexto,
            TransactionTemplate transacao,
            Clock relogio) {
        this.provisionamento = provisionamento;
        this.times = times;
        this.usuarios = usuarios;
        this.links = links;
        this.eventos = eventos;
        this.codificador = codificador;
        this.contexto = contexto;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    /**
     * @param time nome do time no cadastro, ou do time novo quando há sigla
     * @param siglaDoTimeNovo nula para usar um time que já está no cadastro
     * @param nomeDoClube nulo para usar o nome do time
     */
    public record Pedido(
            String time,
            String siglaDoTimeNovo,
            String nomeDoClube,
            Serie serie,
            String nomeDoGestor,
            String emailDoGestor) {}

    public record ClubeCriado(UUID clubeId, String nome, LinksDeSenha.Link convite, boolean emailEnviado) {}

    private record Gravado(String nome, Usuario gestor, LinksDeSenha.Link convite) {}

    public ClubeCriado criar(Pedido pedido) {
        UUID clubeId = UUID.randomUUID();
        Gravado gravado;
        try {
            gravado = contexto.executarComo(clubeId, () -> transacao.execute(status -> gravar(clubeId, pedido)));
        } catch (DataIntegrityViolationException e) {
            if (GestaoDeUsuarios.violou(e, "uq_usuario_email")) {
                throw GestaoDeUsuarios.emailEmUso();
            }
            if (!GestaoDeUsuarios.violou(e, "uq_clube_time")) {
                throw e;
            }
            // A RLS não deixa ver o clube dos outros: quem acusa o time repetido é a restrição do banco.
            throw new ConflitoException("O time \"" + pedido.time() + "\" já tem um clube cadastrado.");
        }
        boolean enviado = links.enviarConvite(gravado.gestor(), gravado.nome(), gravado.convite());
        return new ClubeCriado(clubeId, gravado.nome(), gravado.convite(), enviado);
    }

    private Gravado gravar(UUID clubeId, Pedido pedido) {
        Usuario gestor = Usuario.convidado(
                clubeId,
                pedido.nomeDoGestor(),
                pedido.emailDoGestor(),
                codificador.codificar(TokenRenovacao.gerarValorBruto()),
                Perfil.GESTOR);
        if (usuarios.paraAutenticacaoPorEmail(gestor.email()).isPresent()) {
            throw GestaoDeUsuarios.emailEmUso();
        }
        Time time = pedido.siglaDoTimeNovo() == null
                ? doCadastro(pedido.time())
                : novo(pedido.time(), pedido.siglaDoTimeNovo());
        String nome = pedido.nomeDoClube() == null ? time.nome() : pedido.nomeDoClube();
        provisionamento.gravar(clubeId, time, nome, pedido.serie());
        Usuario salvo = usuarios.salvar(gestor);
        eventos.registrar(EventoDeUsuario.de(salvo, null, EventoDeUsuario.Tipo.CONVIDADO, relogio.instant())
                .comPerfis(null, Perfil.GESTOR));
        return new Gravado(nome, salvo, links.criar(salvo, TipoDeTokenDeSenha.CONVITE));
    }

    private Time doCadastro(String nome) {
        String chave = TextoDeBusca.normalizar(nome);
        List<Time> achados = times.buscar(chave, new PedidoPagina(0, PedidoPagina.TAMANHO_MAXIMO))
                .itens();
        return achados.stream()
                .filter(t -> t.nomeBusca().equals(chave))
                .findFirst()
                .orElseThrow(() -> {
                    String sugestoes =
                            achados.stream().limit(SUGESTOES).map(Time::nome).collect(Collectors.joining(", "));
                    return new IllegalArgumentException("O time \"" + nome + "\" não está no cadastro."
                            + (sugestoes.isEmpty() ? "" : " Parecidos: " + sugestoes + ".")
                            + " Para criar um time novo, informe também a sigla.");
                });
    }

    private Time novo(String nome, String sigla) {
        Time time = Time.novo(nome, sigla);
        if (times.existeComNome(time.nomeBusca())) {
            throw new ConflitoException("O time \"" + time.nome() + "\" já está no cadastro: não informe a sigla.");
        }
        return times.salvar(time);
    }
}
