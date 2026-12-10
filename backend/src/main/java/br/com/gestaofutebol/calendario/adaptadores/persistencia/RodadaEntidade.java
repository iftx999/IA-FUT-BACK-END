package br.com.gestaofutebol.calendario.adaptadores.persistencia;

import br.com.gestaofutebol.calendario.dominio.Rodada;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "rodada")
class RodadaEntidade {

    @Id
    private UUID id;

    @Column(name = "clube_id", nullable = false, updatable = false)
    private UUID clubeId;

    @Column(name = "competicao_id", nullable = false, updatable = false)
    private UUID competicaoId;

    @Column(nullable = false, updatable = false)
    private int numero;

    @Column(length = 60)
    private String descricao;

    @CreationTimestamp
    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @UpdateTimestamp
    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    protected RodadaEntidade() {}

    static RodadaEntidade de(Rodada r) {
        RodadaEntidade e = new RodadaEntidade();
        e.id = r.id();
        e.clubeId = r.clubeId();
        e.competicaoId = r.competicaoId();
        e.numero = r.numero();
        e.descricao = r.descricao();
        return e;
    }

    void copiar(Rodada r) {
        descricao = r.descricao();
    }

    Rodada paraDominio() {
        return new Rodada(id, clubeId, competicaoId, numero, descricao);
    }
}
