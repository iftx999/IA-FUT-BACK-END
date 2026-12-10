package br.com.gestaofutebol.clube.adaptadores.persistencia;

import br.com.gestaofutebol.clube.dominio.Time;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "time_futebol")
class TimeEntidade {

    @Id
    private UUID id;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(nullable = false, length = 10)
    private String sigla;

    @Column(name = "nome_busca", nullable = false, length = 120)
    private String nomeBusca;

    @CreationTimestamp
    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @UpdateTimestamp
    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    protected TimeEntidade() {}

    static TimeEntidade de(Time t) {
        TimeEntidade e = new TimeEntidade();
        e.id = t.id();
        e.copiar(t);
        return e;
    }

    void copiar(Time t) {
        nome = t.nome();
        sigla = t.sigla();
        nomeBusca = t.nomeBusca();
    }

    Time paraDominio() {
        return new Time(id, nome, sigla);
    }
}
