package br.com.gestaofutebol.medico.adaptadores.persistencia;

import br.com.gestaofutebol.medico.dominio.AcessoDadoMedico;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Trilha de auditoria: só inserção (o banco também nega UPDATE e DELETE ao papel da aplicação). */
@Entity
@Immutable
@Table(name = "acesso_dado_medico")
class AcessoDadoMedicoEntidade {

    @Id
    private UUID id;

    @Column(name = "clube_id", nullable = false, updatable = false)
    private UUID clubeId;

    @Column(name = "usuario_id", nullable = false, updatable = false)
    private UUID usuarioId;

    @Column(name = "atleta_id", nullable = false, updatable = false)
    private UUID atletaId;

    @Column(name = "acessado_em", nullable = false, updatable = false)
    private Instant acessadoEm;

    protected AcessoDadoMedicoEntidade() {}

    static AcessoDadoMedicoEntidade de(AcessoDadoMedico a) {
        AcessoDadoMedicoEntidade e = new AcessoDadoMedicoEntidade();
        e.id = a.id();
        e.clubeId = a.clubeId();
        e.usuarioId = a.usuarioId();
        e.atletaId = a.atletaId();
        e.acessadoEm = a.acessadoEm();
        return e;
    }

    AcessoDadoMedico paraDominio() {
        return new AcessoDadoMedico(id, clubeId, usuarioId, atletaId, acessadoEm);
    }
}
