package br.com.gestaofutebol.tatica.adaptadores.persistencia;

import br.com.gestaofutebol.tatica.dominio.Ponto;
import br.com.gestaofutebol.tatica.dominio.Seta;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.math.BigDecimal;
import java.util.UUID;

@Embeddable
class SetaEmbutida {

    @Column(name = "clube_id", nullable = false)
    private UUID clubeId;

    @Column(nullable = false)
    private short ordem;

    @Column(name = "atleta_id", nullable = false)
    private UUID atletaId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Seta.Funcao funcao;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal x;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal y;

    protected SetaEmbutida() {}

    SetaEmbutida(UUID clubeId, int ordem, Seta seta) {
        this.clubeId = clubeId;
        this.ordem = (short) ordem;
        this.atletaId = seta.atletaId();
        this.funcao = seta.funcao();
        this.x = BigDecimal.valueOf(seta.destino().x());
        this.y = BigDecimal.valueOf(seta.destino().y());
    }

    int ordem() {
        return ordem;
    }

    Seta paraDominio() {
        return new Seta(atletaId, funcao, new Ponto(x.doubleValue(), y.doubleValue()));
    }
}
