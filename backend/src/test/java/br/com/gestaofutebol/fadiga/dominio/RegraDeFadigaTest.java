package br.com.gestaofutebol.fadiga.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class RegraDeFadigaTest {

    @Test
    void regraAtivaPrecisaDeLimite() {
        assertThatThrownBy(() -> new RegraDeFadiga(TipoDeRegra.CARGA_DE_TREINO, 7, null, NivelDeFadiga.ALTA, true))
                .hasMessageContaining("limite");
        assertThat(new RegraDeFadiga(TipoDeRegra.CARGA_DE_TREINO, 7, null, NivelDeFadiga.ALTA, false).ativa())
                .isFalse();
    }

    @Test
    void nivelDeRegraEMediaOuAlta() {
        assertThatThrownBy(() ->
                        new RegraDeFadiga(TipoDeRegra.MINUTOS_JOGADOS, 7, BigDecimal.TEN, NivelDeFadiga.BAIXA, true))
                .hasMessageContaining("média ou alta");
    }

    @Test
    void janelaObrigatoriaMenosNoIntervalo() {
        assertThatThrownBy(() ->
                        new RegraDeFadiga(TipoDeRegra.MINUTOS_JOGADOS, null, BigDecimal.TEN, NivelDeFadiga.ALTA, true))
                .hasMessageContaining("janela");
        assertThatThrownBy(() ->
                        new RegraDeFadiga(TipoDeRegra.MINUTOS_JOGADOS, 57, BigDecimal.TEN, NivelDeFadiga.ALTA, true))
                .hasMessageContaining("janela");
        assertThatThrownBy(() ->
                        new RegraDeFadiga(TipoDeRegra.INTERVALO_CURTO, 7, BigDecimal.TEN, NivelDeFadiga.ALTA, true))
                .hasMessageContaining("não usa janela");
    }

    @Test
    void limiteInteiroEDentroDaFaixa() {
        assertThatThrownBy(() -> new RegraDeFadiga(
                        TipoDeRegra.JOGOS_NA_JANELA, 7, new BigDecimal("2.5"), NivelDeFadiga.ALTA, true))
                .hasMessageContaining("inteiro");
        assertThatThrownBy(() -> new RegraDeFadiga(
                        TipoDeRegra.JOGOS_NA_JANELA, 7, new BigDecimal("31"), NivelDeFadiga.ALTA, true))
                .hasMessageContaining("1 a 30");
        assertThatThrownBy(() ->
                        new RegraDeFadiga(TipoDeRegra.MINUTOS_JOGADOS, 7, BigDecimal.ZERO, NivelDeFadiga.ALTA, true))
                .hasMessageContaining("limite");
        assertThat(new RegraDeFadiga(TipoDeRegra.CARGA_DE_TREINO, 7, new BigDecimal("2450.5"), NivelDeFadiga.ALTA, true)
                        .limite())
                .isEqualByComparingTo("2450.5");
    }

    @Test
    void configuracaoRecusaRegraRepetida() {
        var r = new RegraDeFadiga(TipoDeRegra.MINUTOS_JOGADOS, 7, new BigDecimal("180"), NivelDeFadiga.MEDIA, true);
        var mesma =
                new RegraDeFadiga(TipoDeRegra.MINUTOS_JOGADOS, 7, new BigDecimal("180.00"), NivelDeFadiga.ALTA, true);
        assertThatThrownBy(() -> ConfiguracaoDeFadiga.sugerida(List.of(r, mesma)))
                .hasMessageContaining("iguais");
    }
}
