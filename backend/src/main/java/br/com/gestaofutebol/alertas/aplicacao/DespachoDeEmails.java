package br.com.gestaofutebol.alertas.aplicacao;

import br.com.gestaofutebol.alertas.dominio.Notificacao;
import br.com.gestaofutebol.alertas.dominio.Notificacoes;
import br.com.gestaofutebol.alertas.dominio.Prioridade;
import br.com.gestaofutebol.alertas.dominio.TipoAlerta;
import br.com.gestaofutebol.compartilhado.aplicacao.CanalEmail;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.identidade.dominio.Usuarios;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Envia os e-mails de alerta vencidos de um clube, um e-mail por usuário com os alertas agrupados
 * por tipo. Roda depois do commit de quem gerou o alerta (fora da requisição) e no agendamento,
 * que pega os adiados pelo horário silencioso e as falhas. O conteúdo nunca vai para log.
 */
@Service
public class DespachoDeEmails {

    private static final Logger LOG = LoggerFactory.getLogger(DespachoDeEmails.class);

    private final Notificacoes notificacoes;
    private final Usuarios usuarios;
    private final CanalEmail canal;
    private final ContextoDeClube contexto;
    private final TransactionTemplate transacao;
    private final Clock relogio;
    private final int maximoTentativas;
    private final String urlDoApp;

    public DespachoDeEmails(
            Notificacoes notificacoes,
            Usuarios usuarios,
            CanalEmail canal,
            ContextoDeClube contexto,
            PlatformTransactionManager transacoes,
            Clock relogio,
            @Value("${gf.alertas.email.maximo-tentativas}") int maximoTentativas,
            @Value("${gf.alertas.url-do-app}") String urlDoApp) {
        this.notificacoes = notificacoes;
        this.usuarios = usuarios;
        this.canal = canal;
        this.contexto = contexto;
        this.transacao = new TransactionTemplate(transacoes);
        this.transacao.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.relogio = relogio;
        this.maximoTentativas = maximoTentativas;
        this.urlDoApp = urlDoApp;
    }

    public int maximoTentativas() {
        return maximoTentativas;
    }

    @Async
    @TransactionalEventListener
    public void aposCommit(EmailsAgendados evento) {
        enviarDevidos(evento.clubeId());
    }

    /** @return quantos e-mails saíram */
    public int enviarDevidos(UUID clubeId) {
        if (!canal.disponivel()) {
            return 0;
        }
        Integer enviados = contexto.executarComo(clubeId, () -> transacao.execute(status -> despachar(clubeId)));
        return enviados == null ? 0 : enviados;
    }

    private int despachar(UUID clubeId) {
        Instant agora = Instant.now(relogio);
        List<Notificacao> devidas = notificacoes.emailsDevidos(clubeId, agora, maximoTentativas);
        if (devidas.isEmpty()) {
            return 0;
        }
        Map<UUID, List<Notificacao>> porUsuario = devidas.stream()
                .collect(Collectors.groupingBy(Notificacao::usuarioId, LinkedHashMap::new, Collectors.toList()));
        Map<UUID, Usuario> destinatarios = usuarios.porIds(clubeId, porUsuario.keySet()).stream()
                .collect(Collectors.toMap(Usuario::id, Function.identity()));
        List<UUID> concluidas = new ArrayList<>();
        List<UUID> falhas = new ArrayList<>();
        int enviados = 0;
        for (var entrada : porUsuario.entrySet()) {
            List<UUID> ids = entrada.getValue().stream().map(Notificacao::id).toList();
            Usuario usuario = destinatarios.get(entrada.getKey());
            if (usuario == null || !usuario.ativo()) {
                // Usuário desativado depois do alerta: o e-mail é descartado (fica só o registro).
                concluidas.addAll(ids);
                continue;
            }
            try {
                canal.enviar(usuario.email(), assunto(entrada.getValue()), corpo(usuario, entrada.getValue()));
                concluidas.addAll(ids);
                enviados++;
            } catch (RuntimeException e) {
                LOG.warn(
                        "Falha ao enviar e-mail de alertas: usuario={} erro={}",
                        usuario.id(),
                        e.getClass().getSimpleName());
                falhas.addAll(ids);
            }
        }
        notificacoes.marcarEmailEnviado(concluidas, agora);
        notificacoes.registrarFalhaDeEmail(falhas);
        return enviados;
    }

    static String assunto(List<Notificacao> lista) {
        if (lista.size() == 1) {
            return lista.getFirst().titulo();
        }
        long criticos =
                lista.stream().filter(n -> n.prioridade() == Prioridade.CRITICO).count();
        return lista.size() + " alertas do elenco"
                + (criticos > 0 ? " (" + criticos + " crítico" + (criticos > 1 ? "s" : "") + ")" : "");
    }

    private String corpo(Usuario usuario, List<Notificacao> lista) {
        Map<TipoAlerta, List<Notificacao>> porTipo = lista.stream()
                .collect(Collectors.groupingBy(
                        Notificacao::tipo, () -> new EnumMap<>(TipoAlerta.class), Collectors.toList()));
        StringBuilder texto = new StringBuilder("Olá, ").append(usuario.nome()).append(".\n");
        porTipo.forEach((tipo, itens) -> {
            texto.append('\n').append(tipo.rotulo()).append('\n');
            itens.forEach(n -> texto.append("- ")
                    .append(n.titulo())
                    .append(". ")
                    .append(n.mensagem())
                    .append(n.link() == null ? "" : " Abrir: " + urlDoApp + n.link())
                    .append('\n'));
        });
        texto.append("\nVeja no painel: ").append(urlDoApp).append("/notificacoes\n");
        texto.append("Para mudar o que você recebe: ").append(urlDoApp).append("/notificacoes/preferencias\n");
        return texto.toString();
    }
}
