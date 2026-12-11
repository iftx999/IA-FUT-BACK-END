package br.com.gestaofutebol.privacidade.aplicacao;

import br.com.gestaofutebol.compartilhado.aplicacao.Calendario;
import br.com.gestaofutebol.compartilhado.aplicacao.ConflitoException;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Atletas;
import br.com.gestaofutebol.identidade.aplicacao.ConsultaUsuarios;
import br.com.gestaofutebol.privacidade.dominio.PedidoDoTitular;
import br.com.gestaofutebol.privacidade.dominio.PedidoDoTitular.Situacao;
import br.com.gestaofutebol.privacidade.dominio.PedidosDoTitular;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Pedidos dos atletas sobre os próprios dados (T040). O GESTOR registra e conclui; o MEDICO só lê, para
 * saber quando entregar a parte clínica.
 */
@Service
public class PedidosDoTitularServico {

    /** Pedido com os nomes para exibição. {@code concluidoPor} é nulo enquanto está aberto. */
    public record PedidoDetalhado(
            PedidoDoTitular pedido, String atleta, String registradoPor, String concluidoPor, boolean vencido) {}

    private final PedidosDoTitular pedidos;
    private final Atletas atletas;
    private final ConsultaUsuarios usuarios;
    private final ContextoDeClube contexto;
    private final Calendario calendario;
    private final Clock relogio;
    private final PropriedadesDaPrivacidade propriedades;

    public PedidosDoTitularServico(
            PedidosDoTitular pedidos,
            Atletas atletas,
            ConsultaUsuarios usuarios,
            ContextoDeClube contexto,
            Calendario calendario,
            Clock relogio,
            PropriedadesDaPrivacidade propriedades) {
        this.pedidos = pedidos;
        this.atletas = atletas;
        this.usuarios = usuarios;
        this.contexto = contexto;
        this.calendario = calendario;
        this.relogio = relogio;
        this.propriedades = propriedades;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('GESTOR', 'MEDICO')")
    public Pagina<PedidoDetalhado> listar(boolean abertos, PedidoPagina pagina) {
        Pagina<PedidoDoTitular> encontrados = pedidos.listar(contexto.clubeAtual(), abertos, pagina);
        List<PedidoDetalhado> itens = detalhar(encontrados.itens());
        return new Pagina<>(itens, encontrados.pagina(), encontrados.tamanho(), encontrados.total());
    }

    @Transactional
    @PreAuthorize("hasRole('GESTOR')")
    public PedidoDetalhado registrar(
            UUID autor, UUID atletaId, PedidoDoTitular.Tipo tipo, String detalhe, LocalDate recebidoEm) {
        UUID clubeId = contexto.clubeAtual();
        atletas.porId(clubeId, atletaId).orElseThrow(() -> new RecursoNaoEncontradoException("Atleta não encontrado."));
        PedidoDoTitular novo = PedidoDoTitular.registrar(
                clubeId,
                atletaId,
                tipo,
                detalhe,
                recebidoEm,
                propriedades.prazoDoPedidoDias(),
                calendario.hoje(),
                autor);
        pedidos.registrar(novo);
        return detalhar(List.of(novo)).getFirst();
    }

    @Transactional
    @PreAuthorize("hasRole('GESTOR')")
    public PedidoDetalhado concluir(UUID autor, UUID pedidoId, Situacao situacao, String resposta) {
        PedidoDoTitular atual = pedidos.porId(contexto.clubeAtual(), pedidoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Pedido não encontrado."));
        if (atual.situacao() != Situacao.ABERTO) {
            throw jaConcluido();
        }
        PedidoDoTitular concluido = atual.concluir(situacao, resposta, autor, Instant.now(relogio));
        if (!pedidos.concluir(concluido)) {
            throw jaConcluido();
        }
        return detalhar(List.of(concluido)).getFirst();
    }

    private static ConflitoException jaConcluido() {
        return new ConflitoException("Este pedido já foi concluído. Se o atleta voltou a pedir, registre outro.");
    }

    private List<PedidoDetalhado> detalhar(List<PedidoDoTitular> lista) {
        Map<UUID, String> nomesDeAtleta = atletas
                .porIds(
                        contexto.clubeAtual(),
                        lista.stream().map(PedidoDoTitular::atletaId).collect(Collectors.toSet()))
                .stream()
                .collect(Collectors.toMap(Atleta::id, Atleta::nome));
        Map<UUID, String> nomesDeUsuario = usuarios.nomes(lista.stream()
                .flatMap(p -> Stream.of(p.registradoPor(), p.concluidoPor()))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet()));
        LocalDate hoje = calendario.hoje();
        return lista.stream()
                .map(p -> new PedidoDetalhado(
                        p,
                        nomesDeAtleta.get(p.atletaId()),
                        nomesDeUsuario.get(p.registradoPor()),
                        p.concluidoPor() == null ? null : nomesDeUsuario.get(p.concluidoPor()),
                        p.vencido(hoje)))
                .toList();
    }
}
