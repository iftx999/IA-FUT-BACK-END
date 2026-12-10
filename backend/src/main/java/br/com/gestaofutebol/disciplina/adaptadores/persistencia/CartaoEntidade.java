package br.com.gestaofutebol.disciplina.adaptadores.persistencia;

import br.com.gestaofutebol.disciplina.dominio.Cartao;
import br.com.gestaofutebol.disciplina.dominio.TipoCartao;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "cartao")
class CartaoEntidade {

    @Id
    private UUID id;

    @Column(name = "clube_id", nullable = false, updatable = false)
    private UUID clubeId;

    @Column(name = "partida_id", nullable = false, updatable = false)
    private UUID partidaId;

    @Column(name = "competicao_id", nullable = false, updatable = false)
    private UUID competicaoId;

    @Column(name = "atleta_id", nullable = false, updatable = false)
    private UUID atletaId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TipoCartao tipo;

    private Integer minuto;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    protected CartaoEntidade() {}

    static CartaoEntidade de(Cartao c) {
        CartaoEntidade e = new CartaoEntidade();
        e.id = c.id();
        e.clubeId = c.clubeId();
        e.partidaId = c.partidaId();
        e.competicaoId = c.competicaoId();
        e.atletaId = c.atletaId();
        e.tipo = c.tipo();
        e.minuto = c.minuto();
        e.criadoEm = c.registradoEm();
        return e;
    }

    Cartao paraDominio() {
        return new Cartao(id, clubeId, partidaId, competicaoId, atletaId, tipo, minuto, criadoEm);
    }
}
