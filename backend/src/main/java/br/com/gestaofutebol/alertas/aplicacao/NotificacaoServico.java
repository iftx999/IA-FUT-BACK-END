package br.com.gestaofutebol.alertas.aplicacao;

import br.com.gestaofutebol.alertas.dominio.HorarioSilencioso;
import br.com.gestaofutebol.alertas.dominio.Notificacao;
import br.com.gestaofutebol.alertas.dominio.Notificacoes;
import br.com.gestaofutebol.alertas.dominio.PreferenciasDeNotificacao;
import br.com.gestaofutebol.alertas.dominio.PreferenciasDoUsuario;
import br.com.gestaofutebol.alertas.dominio.PreferenciasDoUsuario.Canais;
import br.com.gestaofutebol.alertas.dominio.RegraAlerta;
import br.com.gestaofutebol.alertas.dominio.RegrasDeAlerta;
import br.com.gestaofutebol.alertas.dominio.TipoAlerta;
import br.com.gestaofutebol.compartilhado.aplicacao.CanalEmail;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.identidade.dominio.Usuarios;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Painel de notificações (sino) e preferências do próprio usuário. Cada um só vê as suas. */
@Service
public class NotificacaoServico {

    /** Tipo de alerta que chega ao usuário pelo perfil dele, com a regra vigente e os canais escolhidos. */
    public record PreferenciaDoTipo(RegraAlerta regra, Canais canais) {}

    public record Preferencias(
            List<PreferenciaDoTipo> tipos, Optional<HorarioSilencioso> silencio, boolean emailDisponivel) {}

    private final Notificacoes notificacoes;
    private final PreferenciasDeNotificacao preferencias;
    private final RegrasDeAlerta regras;
    private final Usuarios usuarios;
    private final CanalEmail email;
    private final ContextoDeClube contexto;
    private final Clock relogio;

    public NotificacaoServico(
            Notificacoes notificacoes,
            PreferenciasDeNotificacao preferencias,
            RegrasDeAlerta regras,
            Usuarios usuarios,
            CanalEmail email,
            ContextoDeClube contexto,
            Clock relogio) {
        this.notificacoes = notificacoes;
        this.preferencias = preferencias;
        this.regras = regras;
        this.usuarios = usuarios;
        this.email = email;
        this.contexto = contexto;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public Pagina<Notificacao> listar(UUID usuarioId, boolean somenteNaoLidas, PedidoPagina pedido) {
        return notificacoes.doPainel(contexto.clubeAtual(), usuarioId, somenteNaoLidas, pedido);
    }

    @Transactional(readOnly = true)
    public long naoLidas(UUID usuarioId) {
        return notificacoes.naoLidas(contexto.clubeAtual(), usuarioId);
    }

    /** Confirmação de leitura. Idempotente: ler de novo não muda a data. */
    @Transactional
    public Notificacao marcarLida(UUID usuarioId, UUID id) {
        UUID clubeId = contexto.clubeAtual();
        notificacoes
                .porId(clubeId, usuarioId, id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Notificação não encontrada."));
        notificacoes.marcarLida(clubeId, usuarioId, id, Instant.now(relogio));
        return notificacoes.porId(clubeId, usuarioId, id).orElseThrow();
    }

    @Transactional
    public int marcarTodasLidas(UUID usuarioId) {
        return notificacoes.marcarTodasLidas(contexto.clubeAtual(), usuarioId, Instant.now(relogio));
    }

    @Transactional(readOnly = true)
    public Preferencias preferencias(UUID usuarioId) {
        UUID clubeId = contexto.clubeAtual();
        Usuario usuario = usuario(clubeId, usuarioId);
        PreferenciasDoUsuario atuais = preferencias.doUsuario(clubeId, usuarioId);
        List<PreferenciaDoTipo> tipos = Arrays.stream(TipoAlerta.values())
                .map(t -> regras.vigente(clubeId, t))
                .filter(r -> r.destinatarios().contains(usuario.perfil()))
                .map(r -> new PreferenciaDoTipo(r, atuais.canais(r.tipo())))
                .toList();
        return new Preferencias(tipos, atuais.silencio(), email.disponivel());
    }

    @Transactional
    public Preferencias salvarPreferencias(
            UUID usuarioId, Map<TipoAlerta, Canais> canais, Optional<HorarioSilencioso> silencio) {
        UUID clubeId = contexto.clubeAtual();
        usuario(clubeId, usuarioId);
        Map<TipoAlerta, Canais> porTipo = new EnumMap<>(TipoAlerta.class);
        porTipo.putAll(canais);
        preferencias.salvar(clubeId, new PreferenciasDoUsuario(usuarioId, porTipo, silencio));
        return preferencias(usuarioId);
    }

    private Usuario usuario(UUID clubeId, UUID usuarioId) {
        return usuarios.porId(clubeId, usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado."));
    }
}
