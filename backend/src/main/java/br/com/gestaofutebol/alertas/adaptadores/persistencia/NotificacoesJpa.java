package br.com.gestaofutebol.alertas.adaptadores.persistencia;

import br.com.gestaofutebol.alertas.dominio.Notificacao;
import br.com.gestaofutebol.alertas.dominio.Notificacoes;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

@Repository
class NotificacoesJpa implements Notificacoes {

    private final NotificacaoJpaRepository repositorio;

    NotificacoesJpa(NotificacaoJpaRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public Set<UUID> notificadosPor(UUID clubeId, String chave) {
        return new HashSet<>(repositorio.usuariosComChave(clubeId, chave));
    }

    @Override
    public void salvarTodas(Collection<Notificacao> notificacoes) {
        // Na hora: a fila do WhatsApp (SQL direto) referencia estas linhas na mesma transação.
        repositorio.saveAllAndFlush(
                notificacoes.stream().map(NotificacaoEntidade::de).toList());
    }

    @Override
    public Pagina<Notificacao> doPainel(UUID clubeId, UUID usuarioId, boolean somenteNaoLidas, PedidoPagina pedido) {
        PageRequest pagina = PageRequest.of(
                pedido.pagina(), pedido.tamanho(), Sort.by(Sort.Order.desc("criadaEm"), Sort.Order.asc("id")));
        Page<NotificacaoEntidade> resultado = somenteNaoLidas
                ? repositorio.findByClubeIdAndUsuarioIdAndPainelTrueAndLidaEmIsNull(clubeId, usuarioId, pagina)
                : repositorio.findByClubeIdAndUsuarioIdAndPainelTrue(clubeId, usuarioId, pagina);
        return new Pagina<>(
                resultado.map(NotificacaoEntidade::paraDominio).getContent(),
                pedido.pagina(),
                pedido.tamanho(),
                resultado.getTotalElements());
    }

    @Override
    public long naoLidas(UUID clubeId, UUID usuarioId) {
        return repositorio.countByClubeIdAndUsuarioIdAndPainelTrueAndLidaEmIsNull(clubeId, usuarioId);
    }

    @Override
    public Optional<Notificacao> porId(UUID clubeId, UUID usuarioId, UUID id) {
        return repositorio
                .findByIdAndClubeIdAndUsuarioId(id, clubeId, usuarioId)
                .map(NotificacaoEntidade::paraDominio);
    }

    @Override
    public void marcarLida(UUID clubeId, UUID usuarioId, UUID id, Instant quando) {
        repositorio.marcarLida(clubeId, usuarioId, id, quando);
    }

    @Override
    public int marcarTodasLidas(UUID clubeId, UUID usuarioId, Instant quando) {
        return repositorio.marcarTodasLidas(clubeId, usuarioId, quando);
    }

    @Override
    public List<Notificacao> emailsDevidos(UUID clubeId, Instant agora, int maximoTentativas) {
        return repositorio.emailsDevidos(clubeId, agora, maximoTentativas).stream()
                .map(NotificacaoEntidade::paraDominio)
                .toList();
    }

    @Override
    public void marcarEmailEnviado(Collection<UUID> ids, Instant quando) {
        if (!ids.isEmpty()) {
            repositorio.marcarEmailEnviado(ids, quando);
        }
    }

    @Override
    public void mostrarNoPainel(UUID clubeId, UUID id) {
        repositorio.mostrarNoPainel(clubeId, id);
    }

    @Override
    public Optional<Notificacao> porId(UUID clubeId, UUID id) {
        return repositorio.findByIdAndClubeId(id, clubeId).map(NotificacaoEntidade::paraDominio);
    }

    @Override
    public void registrarFalhaDeEmail(Collection<UUID> ids) {
        if (!ids.isEmpty()) {
            repositorio.registrarFalha(ids);
        }
    }
}
