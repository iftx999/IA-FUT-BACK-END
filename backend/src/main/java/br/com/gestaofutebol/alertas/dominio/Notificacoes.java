package br.com.gestaofutebol.alertas.dominio;

import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface Notificacoes {

    /** Usuários que já receberam o fato com esta chave. */
    Set<UUID> notificadosPor(UUID clubeId, String chave);

    void salvarTodas(Collection<Notificacao> notificacoes);

    /** Notificações do painel do usuário, da mais recente. */
    Pagina<Notificacao> doPainel(UUID clubeId, UUID usuarioId, boolean somenteNaoLidas, PedidoPagina pedido);

    long naoLidas(UUID clubeId, UUID usuarioId);

    Optional<Notificacao> porId(UUID clubeId, UUID usuarioId, UUID id);

    void marcarLida(UUID clubeId, UUID usuarioId, UUID id, Instant quando);

    int marcarTodasLidas(UUID clubeId, UUID usuarioId, Instant quando);

    /** E-mails que já podem sair, travados para este despacho (outros despachos pulam). */
    List<Notificacao> emailsDevidos(UUID clubeId, Instant agora, int maximoTentativas);

    void marcarEmailEnviado(Collection<UUID> ids, Instant quando);

    /** O alerta não chegou pelo canal escolhido: passa a aparecer no painel, para não se perder. */
    void mostrarNoPainel(UUID clubeId, UUID id);

    /** Para o despacho, que não age em nome de um usuário. */
    Optional<Notificacao> porId(UUID clubeId, UUID id);

    void registrarFalhaDeEmail(Collection<UUID> ids);
}
