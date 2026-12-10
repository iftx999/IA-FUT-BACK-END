package br.com.gestaofutebol.alertas.adaptadores.persistencia;

import br.com.gestaofutebol.alertas.dominio.Prioridade;
import br.com.gestaofutebol.alertas.dominio.RegraAlerta;
import br.com.gestaofutebol.alertas.dominio.TipoAlerta;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Arrays;
import java.util.UUID;
import java.util.stream.Collectors;

@Entity
@Table(name = "regra_alerta")
class RegraAlertaEntidade {

    @Embeddable
    record Chave(
            @Column(name = "clube_id") UUID clubeId,

            @Enumerated(EnumType.STRING) @Column(name = "tipo")
            TipoAlerta tipo)
            implements Serializable {}

    @EmbeddedId
    private Chave chave;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Prioridade prioridade;

    @Column(nullable = false)
    private String destinatarios;

    @Column(nullable = false)
    private boolean ativa;

    @Column(name = "atualizada_em", nullable = false)
    private Instant atualizadaEm;

    protected RegraAlertaEntidade() {}

    static RegraAlertaEntidade de(RegraAlerta r) {
        RegraAlertaEntidade e = new RegraAlertaEntidade();
        e.chave = new Chave(r.clubeId(), r.tipo());
        e.prioridade = r.prioridade();
        e.destinatarios = r.destinatarios().stream().map(Perfil::name).sorted().collect(Collectors.joining(","));
        e.ativa = r.ativa();
        e.atualizadaEm = Instant.now();
        return e;
    }

    RegraAlerta paraDominio() {
        return new RegraAlerta(
                chave.clubeId(),
                chave.tipo(),
                prioridade,
                Arrays.stream(destinatarios.split(",")).map(Perfil::valueOf).collect(Collectors.toSet()),
                ativa);
    }
}
