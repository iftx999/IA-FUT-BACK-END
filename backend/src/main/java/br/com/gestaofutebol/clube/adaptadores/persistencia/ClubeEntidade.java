package br.com.gestaofutebol.clube.adaptadores.persistencia;

import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.clube.dominio.CorHex;
import br.com.gestaofutebol.clube.dominio.Serie;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "clube")
class ClubeEntidade {

    @Id
    private UUID id;

    @Column(name = "time_id", nullable = false, updatable = false)
    private UUID timeId;

    @Column(nullable = false, length = 120)
    private String nome;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 1)
    private Serie serie;

    @Column(name = "cor_primaria", length = 7)
    private String corPrimaria;

    @Column(name = "cor_secundaria", length = 7)
    private String corSecundaria;

    @CreationTimestamp
    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @UpdateTimestamp
    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    protected ClubeEntidade() {}

    static ClubeEntidade de(Clube c) {
        ClubeEntidade e = new ClubeEntidade();
        e.id = c.id();
        e.timeId = c.timeId();
        e.copiar(c);
        return e;
    }

    void copiar(Clube c) {
        nome = c.nome();
        serie = c.serie();
        corPrimaria = c.corPrimaria() == null ? null : c.corPrimaria().valor();
        corSecundaria = c.corSecundaria() == null ? null : c.corSecundaria().valor();
    }

    Clube paraDominio() {
        return new Clube(id, timeId, nome, serie, CorHex.opcional(corPrimaria), CorHex.opcional(corSecundaria));
    }
}
