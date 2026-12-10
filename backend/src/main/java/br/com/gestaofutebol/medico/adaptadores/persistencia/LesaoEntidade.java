package br.com.gestaofutebol.medico.adaptadores.persistencia;

import br.com.gestaofutebol.medico.dominio.Lesao;
import br.com.gestaofutebol.medico.dominio.SituacaoLesao;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "lesao")
class LesaoEntidade {

    @Id
    private UUID id;

    @Column(name = "clube_id", nullable = false, updatable = false)
    private UUID clubeId;

    @Column(name = "atleta_id", nullable = false, updatable = false)
    private UUID atletaId;

    @Column(nullable = false, length = Lesao.TAMANHO_MAXIMO_TIPO)
    private String tipo;

    @Column(nullable = false)
    private LocalDate data;

    @Column(name = "previsao_retorno")
    private LocalDate previsaoRetorno;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private SituacaoLesao situacao;

    @Column(name = "liberada_em")
    private LocalDate liberadaEm;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    protected LesaoEntidade() {}

    static LesaoEntidade de(Lesao l) {
        LesaoEntidade e = new LesaoEntidade();
        e.id = l.id();
        e.clubeId = l.clubeId();
        e.atletaId = l.atletaId();
        e.tipo = l.tipo();
        e.data = l.data();
        e.previsaoRetorno = l.previsaoRetorno();
        e.situacao = l.situacao();
        e.liberadaEm = l.liberadaEm();
        e.criadoEm = Instant.now();
        e.atualizadoEm = e.criadoEm;
        return e;
    }

    Lesao paraDominio() {
        return new Lesao(id, clubeId, atletaId, tipo, data, previsaoRetorno, situacao, liberadaEm);
    }
}
