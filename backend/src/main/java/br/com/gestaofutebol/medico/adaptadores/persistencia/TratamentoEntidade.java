package br.com.gestaofutebol.medico.adaptadores.persistencia;

import br.com.gestaofutebol.medico.dominio.Tratamento;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "tratamento")
class TratamentoEntidade {

    @Id
    private UUID id;

    @Column(name = "clube_id", nullable = false, updatable = false)
    private UUID clubeId;

    @Column(name = "lesao_id", nullable = false, updatable = false)
    private UUID lesaoId;

    @Column(nullable = false, length = Tratamento.TAMANHO_MAXIMO_PROTOCOLO)
    private String protocolo;

    @Column(nullable = false)
    private LocalDate inicio;

    private LocalDate fim;

    @Column(nullable = false, length = Tratamento.TAMANHO_MAXIMO_RESPONSAVEL)
    private String responsavel;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    protected TratamentoEntidade() {}

    static TratamentoEntidade de(Tratamento t) {
        TratamentoEntidade e = new TratamentoEntidade();
        e.id = t.id();
        e.clubeId = t.clubeId();
        e.lesaoId = t.lesaoId();
        e.protocolo = t.protocolo();
        e.inicio = t.inicio();
        e.fim = t.fim();
        e.responsavel = t.responsavel();
        e.criadoEm = Instant.now();
        e.atualizadoEm = e.criadoEm;
        return e;
    }

    Tratamento paraDominio() {
        return new Tratamento(id, clubeId, lesaoId, protocolo, inicio, fim, responsavel);
    }
}
