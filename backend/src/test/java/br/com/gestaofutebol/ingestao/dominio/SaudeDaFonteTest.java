package br.com.gestaofutebol.ingestao.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SaudeDaFonteTest {

    private static final Instant AGORA = Instant.parse("2026-12-08T12:00:00Z");

    private static FonteDados fonte(boolean ativa) {
        return new FonteDados(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "Fonte",
                TipoDeFonte.API_ESPORTIVA,
                null,
                "teste",
                BigDecimal.ONE,
                ModoDeUso.ALIMENTA_RELATORIO,
                ativa,
                List.of(Duration.ofHours(2)));
    }

    private static EstatisticasDaFonte numeros(boolean ultimaFalhou, int recentes, int falhas) {
        return new EstatisticasDaFonte(
                AGORA.minusSeconds(3600),
                AGORA,
                ultimaFalhou,
                ultimaFalhou ? "timeout" : null,
                recentes,
                falhas,
                800L,
                1024);
    }

    @Test
    void ativaComUltimaColetaBoa() {
        var saude = SaudeDaFonte.de(fonte(true), numeros(false, 4, 1), AGORA.plusSeconds(60));
        assertThat(saude.status()).isEqualTo(StatusDaFonte.ATIVA);
        assertThat(saude.taxaDeFalha()).contains(0.25);
        assertThat(saude.proximaColeta()).isEqualTo(AGORA.plusSeconds(60));
    }

    @Test
    void ultimaColetaFalhaDeixaAFonteComFalha() {
        assertThat(SaudeDaFonte.de(fonte(true), numeros(true, 2, 2), null).status())
                .isEqualTo(StatusDaFonte.COM_FALHA);
    }

    @Test
    void pausadaEDesativadaMesmoComFalhaESemProximaColeta() {
        var saude = SaudeDaFonte.de(fonte(false), numeros(true, 2, 2), AGORA.plusSeconds(60));
        assertThat(saude.status()).isEqualTo(StatusDaFonte.DESATIVADA);
        assertThat(saude.proximaColeta()).isNull();
    }

    @Test
    void semColetasNaoInventaTaxa() {
        var saude = SaudeDaFonte.de(fonte(true), null, null);
        assertThat(saude.status()).isEqualTo(StatusDaFonte.ATIVA);
        assertThat(saude.taxaDeFalha()).isEmpty();
        assertThat(saude.estatisticas().ultimaComSucesso()).isNull();
    }
}
