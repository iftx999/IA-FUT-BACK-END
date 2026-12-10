package br.com.gestaofutebol.elenco.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ContratoTest {

    private final Atleta atleta =
            Atleta.novo(UUID.randomUUID(), "Ana", Posicao.ZAGUEIRO, LocalDate.of(2000, 1, 1), LocalDate.of(2026, 1, 1));

    @Test
    void herdaAtletaEClube() {
        Contrato c = Contrato.novo(atleta, LocalDate.of(2026, 1, 1), LocalDate.of(2027, 12, 31));
        assertThat(c.atletaId()).isEqualTo(atleta.id());
        assertThat(c.clubeId()).isEqualTo(atleta.clubeId());
    }

    @Test
    void fimNaoPodeSerAntesDoInicio() {
        LocalDate dia = LocalDate.of(2026, 6, 1);
        assertThat(Contrato.novo(atleta, dia, dia).fim()).isEqualTo(dia);
        assertThatThrownBy(() -> Contrato.novo(atleta, dia, dia.minusDays(1)))
                .isInstanceOf(IllegalArgumentException.class);
        Contrato c = Contrato.novo(atleta, dia, dia.plusYears(1));
        assertThatThrownBy(() -> c.comPeriodo(dia, dia.minusYears(1))).isInstanceOf(IllegalArgumentException.class);
    }
}
