package br.com.gestaofutebol.alertas.adaptadores.persistencia;

import br.com.gestaofutebol.alertas.dominio.Notificacao;
import br.com.gestaofutebol.alertas.dominio.Prioridade;
import br.com.gestaofutebol.alertas.dominio.TipoAlerta;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notificacao")
class NotificacaoEntidade {

    @Id
    private UUID id;

    @Column(name = "clube_id", nullable = false, updatable = false)
    private UUID clubeId;

    @Column(name = "usuario_id", nullable = false, updatable = false)
    private UUID usuarioId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private TipoAlerta tipo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private Prioridade prioridade;

    @Column(name = "atleta_id", updatable = false)
    private UUID atletaId;

    @Column(nullable = false, updatable = false)
    private String chave;

    @Column(nullable = false, updatable = false)
    private String titulo;

    @Column(nullable = false, updatable = false)
    private String mensagem;

    @Column(updatable = false)
    private String link;

    @Column(nullable = false, updatable = false)
    private boolean painel;

    @Column(name = "criada_em", nullable = false, updatable = false)
    private Instant criadaEm;

    @Column(name = "lida_em")
    private Instant lidaEm;

    @Column(name = "email_enviar_em", updatable = false)
    private Instant emailEnviarEm;

    @Column(name = "email_enviado_em")
    private Instant emailEnviadoEm;

    @Column(name = "email_tentativas", nullable = false)
    private short emailTentativas;

    protected NotificacaoEntidade() {}

    static NotificacaoEntidade de(Notificacao n) {
        NotificacaoEntidade e = new NotificacaoEntidade();
        e.id = n.id();
        e.clubeId = n.clubeId();
        e.usuarioId = n.usuarioId();
        e.tipo = n.tipo();
        e.prioridade = n.prioridade();
        e.atletaId = n.atletaId();
        e.chave = n.chave();
        e.titulo = n.titulo();
        e.mensagem = n.mensagem();
        e.link = n.link();
        e.painel = n.painel();
        e.criadaEm = n.criadaEm();
        e.lidaEm = n.lidaEm();
        e.emailEnviarEm = n.emailEnviarEm();
        e.emailEnviadoEm = n.emailEnviadoEm();
        return e;
    }

    Notificacao paraDominio() {
        return new Notificacao(
                id,
                clubeId,
                usuarioId,
                tipo,
                prioridade,
                atletaId,
                chave,
                titulo,
                mensagem,
                link,
                painel,
                criadaEm,
                lidaEm,
                emailEnviarEm,
                emailEnviadoEm);
    }
}
