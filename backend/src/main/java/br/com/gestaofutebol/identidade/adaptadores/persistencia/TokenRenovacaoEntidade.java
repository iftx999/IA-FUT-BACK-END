package br.com.gestaofutebol.identidade.adaptadores.persistencia;

import br.com.gestaofutebol.identidade.dominio.TokenRenovacao;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(name = "token_renovacao")
class TokenRenovacaoEntidade {

    @Id
    private UUID id;

    @Column(name = "usuario_id", nullable = false)
    private UUID usuarioId;

    @Column(nullable = false, length = 64, unique = true)
    private String hash;

    @Column(name = "expira_em", nullable = false)
    private Instant expiraEm;

    @Column(name = "revogado_em")
    private Instant revogadoEm;

    @CreationTimestamp
    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    protected TokenRenovacaoEntidade() {}

    static TokenRenovacaoEntidade de(TokenRenovacao t) {
        TokenRenovacaoEntidade e = new TokenRenovacaoEntidade();
        e.id = t.id();
        e.usuarioId = t.usuarioId();
        e.hash = t.hash();
        e.expiraEm = t.expiraEm();
        e.revogadoEm = t.revogadoEm();
        return e;
    }

    void atualizarRevogacao(Instant quando) {
        revogadoEm = quando;
    }

    TokenRenovacao paraDominio() {
        return new TokenRenovacao(id, usuarioId, hash, expiraEm, revogadoEm);
    }
}
