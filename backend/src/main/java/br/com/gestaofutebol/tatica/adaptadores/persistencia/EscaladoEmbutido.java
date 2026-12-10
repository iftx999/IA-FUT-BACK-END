package br.com.gestaofutebol.tatica.adaptadores.persistencia;

import br.com.gestaofutebol.tatica.dominio.Ponto;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.math.BigDecimal;
import java.util.UUID;

@Embeddable
class EscaladoEmbutido {

    @Column(name = "clube_id", nullable = false)
    private UUID clubeId;

    @Column(name = "atleta_id", nullable = false)
    private UUID atletaId;

    @Column(nullable = false)
    private boolean titular;

    @Column(nullable = false)
    private short ordem;

    @Column(precision = 5, scale = 2)
    private BigDecimal x;

    @Column(precision = 5, scale = 2)
    private BigDecimal y;

    protected EscaladoEmbutido() {}

    EscaladoEmbutido(UUID clubeId, UUID atletaId, boolean titular, int ordem, Ponto livre) {
        this.clubeId = clubeId;
        this.atletaId = atletaId;
        this.titular = titular;
        this.ordem = (short) ordem;
        this.x = livre == null ? null : BigDecimal.valueOf(livre.x());
        this.y = livre == null ? null : BigDecimal.valueOf(livre.y());
    }

    UUID atletaId() {
        return atletaId;
    }

    boolean titular() {
        return titular;
    }

    /** Nulo quando o titular fica no lugar da vaga. */
    Ponto livre() {
        return x == null ? null : new Ponto(x.doubleValue(), y.doubleValue());
    }

    int ordem() {
        return ordem;
    }
}
