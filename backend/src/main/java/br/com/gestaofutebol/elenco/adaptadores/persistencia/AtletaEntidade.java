package br.com.gestaofutebol.elenco.adaptadores.persistencia;

import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Posicao;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "atleta")
class AtletaEntidade {

    @Id
    private UUID id;

    @Column(name = "clube_id", nullable = false, updatable = false)
    private UUID clubeId;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(name = "nome_busca", nullable = false, length = 120)
    private String nomeBusca;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Posicao posicao;

    @Column(name = "data_nascimento", nullable = false)
    private LocalDate dataNascimento;

    @Column(nullable = false)
    private boolean ativo;

    @CreationTimestamp
    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @UpdateTimestamp
    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    protected AtletaEntidade() {}

    static AtletaEntidade de(Atleta a) {
        AtletaEntidade e = new AtletaEntidade();
        e.id = a.id();
        e.clubeId = a.clubeId();
        e.copiar(a);
        return e;
    }

    void copiar(Atleta a) {
        nome = a.nome();
        nomeBusca = a.nomeParaBusca();
        posicao = a.posicao();
        dataNascimento = a.dataNascimento();
        ativo = a.ativo();
    }

    Atleta paraDominio() {
        return new Atleta(id, clubeId, nome, posicao, dataNascimento, ativo);
    }
}
