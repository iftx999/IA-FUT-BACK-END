package br.com.gestaofutebol.elenco.adaptadores.persistencia;

import br.com.gestaofutebol.elenco.dominio.Contrato;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "contrato")
class ContratoEntidade {

    @Id
    private UUID id;

    @Column(name = "clube_id", nullable = false, updatable = false)
    private UUID clubeId;

    @Column(name = "atleta_id", nullable = false, updatable = false)
    private UUID atletaId;

    @Column(nullable = false)
    private LocalDate inicio;

    @Column(nullable = false)
    private LocalDate fim;

    @CreationTimestamp
    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @UpdateTimestamp
    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    protected ContratoEntidade() {}

    static ContratoEntidade de(Contrato c) {
        ContratoEntidade e = new ContratoEntidade();
        e.id = c.id();
        e.clubeId = c.clubeId();
        e.atletaId = c.atletaId();
        e.copiar(c);
        return e;
    }

    void copiar(Contrato c) {
        inicio = c.inicio();
        fim = c.fim();
    }

    Contrato paraDominio() {
        return new Contrato(id, clubeId, atletaId, inicio, fim);
    }
}
