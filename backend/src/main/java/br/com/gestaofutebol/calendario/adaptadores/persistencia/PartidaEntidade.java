package br.com.gestaofutebol.calendario.adaptadores.persistencia;

import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.Placar;
import br.com.gestaofutebol.calendario.dominio.SituacaoPartida;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "partida")
class PartidaEntidade {

    @Id
    private UUID id;

    @Column(name = "clube_id", nullable = false, updatable = false)
    private UUID clubeId;

    @Column(name = "competicao_id", nullable = false, updatable = false)
    private UUID competicaoId;

    @Column(name = "rodada_id", nullable = false)
    private UUID rodadaId;

    @Column(name = "data_hora", nullable = false)
    private Instant dataHora;

    @Column(name = "mandante_id", nullable = false)
    private UUID mandanteId;

    @Column(name = "visitante_id", nullable = false)
    private UUID visitanteId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SituacaoPartida situacao;

    @Column(name = "gols_mandante")
    private Integer golsMandante;

    @Column(name = "gols_visitante")
    private Integer golsVisitante;

    @Column(name = "encerramento_publicado", nullable = false)
    private boolean encerramentoPublicado;

    @Column(name = "resultado_manual", nullable = false)
    private boolean resultadoManual;

    @CreationTimestamp
    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @UpdateTimestamp
    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    protected PartidaEntidade() {}

    static PartidaEntidade de(Partida p) {
        PartidaEntidade e = new PartidaEntidade();
        e.id = p.id();
        e.clubeId = p.clubeId();
        e.competicaoId = p.competicaoId();
        e.copiar(p);
        return e;
    }

    void copiar(Partida p) {
        rodadaId = p.rodadaId();
        dataHora = p.dataHora();
        mandanteId = p.mandanteId();
        visitanteId = p.visitanteId();
        situacao = p.situacao();
        golsMandante = p.placarOpcional().map(Placar::golsMandante).orElse(null);
        golsVisitante = p.placarOpcional().map(Placar::golsVisitante).orElse(null);
        encerramentoPublicado = p.encerramentoPublicado();
        resultadoManual = p.resultadoManual();
    }

    Partida paraDominio() {
        Placar placar = golsMandante == null ? null : new Placar(golsMandante, golsVisitante);
        return new Partida(
                id,
                clubeId,
                competicaoId,
                rodadaId,
                dataHora,
                mandanteId,
                visitanteId,
                situacao,
                placar,
                encerramentoPublicado,
                resultadoManual);
    }
}
