package br.com.gestaofutebol.ingestao.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.gestaofutebol.identidade.dominio.Perfil;
import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PoliticaDoCatalogoTest {

    private static Map<TipoDeFonte, BigDecimal> pesos() {
        var pesos = new EnumMap<TipoDeFonte, BigDecimal>(TipoDeFonte.class);
        pesos.put(TipoDeFonte.OFICIAL, new BigDecimal("0.95"));
        pesos.put(TipoDeFonte.API_ESPORTIVA, new BigDecimal("0.90"));
        pesos.put(TipoDeFonte.ESTATISTICA_ABERTA, new BigDecimal("0.60"));
        pesos.put(TipoDeFonte.IMPRENSA, new BigDecimal("0.40"));
        pesos.put(TipoDeFonte.DEFINIDA_PELO_CLUBE, new BigDecimal("0.50"));
        return pesos;
    }

    private final PoliticaDoCatalogo politica = new PoliticaDoCatalogo(pesos());

    @Test
    void pesoVazioAssumeOPadraoDoTipoEPesoInformadoVale() {
        assertThat(politica.pesoInicial(TipoDeFonte.IMPRENSA, null)).isEqualByComparingTo("0.40");
        assertThat(politica.pesoInicial(TipoDeFonte.OFICIAL, null)).isEqualByComparingTo("0.95");
        assertThat(politica.pesoInicial(TipoDeFonte.IMPRENSA, new BigDecimal("0.7")))
                .isEqualByComparingTo("0.7");
    }

    @Test
    void imprensaSempreNasceSoAlertar() {
        assertThat(politica.modoInicial(TipoDeFonte.IMPRENSA, ModoDeUso.ALIMENTA_RELATORIO))
                .isEqualTo(ModoDeUso.SO_ALERTAR);
        assertThat(politica.modoInicial(TipoDeFonte.IMPRENSA, null)).isEqualTo(ModoDeUso.SO_ALERTAR);
        assertThat(politica.modoFixoNaCriacao(TipoDeFonte.IMPRENSA)).isTrue();
    }

    @Test
    void demaisTiposAceitamOModoPedidoESemPedidoUsamOPadrao() {
        assertThat(politica.modoInicial(TipoDeFonte.OFICIAL, ModoDeUso.SO_ALERTAR))
                .isEqualTo(ModoDeUso.SO_ALERTAR);
        assertThat(politica.modoInicial(TipoDeFonte.OFICIAL, null)).isEqualTo(ModoDeUso.ALIMENTA_RELATORIO);
        assertThat(politica.modoInicial(TipoDeFonte.DEFINIDA_PELO_CLUBE, null)).isEqualTo(ModoDeUso.SO_ALERTAR);
        assertThat(politica.modoInicial(TipoDeFonte.DEFINIDA_PELO_CLUBE, ModoDeUso.ALIMENTA_RELATORIO))
                .isEqualTo(ModoDeUso.ALIMENTA_RELATORIO);
        assertThat(politica.modoFixoNaCriacao(TipoDeFonte.DEFINIDA_PELO_CLUBE)).isFalse();
    }

    @Test
    void configuracaoIncompletaOuForaDaFaixaFalhaNaPartida() {
        var faltando = pesos();
        faltando.remove(TipoDeFonte.IMPRENSA);
        assertThatThrownBy(() -> new PoliticaDoCatalogo(faltando)).hasMessageContaining("IMPRENSA");
        var alto = pesos();
        alto.put(TipoDeFonte.OFICIAL, new BigDecimal("1.5"));
        assertThatThrownBy(() -> new PoliticaDoCatalogo(alto)).hasMessageContaining("0 a 1");
    }

    @Test
    void quemAdicionaFontes() {
        assertThat(QuemAdicionaFontes.PADRAO).isEqualTo(QuemAdicionaFontes.GESTOR_E_ANALISTA);
        assertThat(QuemAdicionaFontes.SO_GESTOR.permite(Perfil.GESTOR)).isTrue();
        assertThat(QuemAdicionaFontes.SO_GESTOR.permite(Perfil.ANALISTA)).isFalse();
        assertThat(QuemAdicionaFontes.GESTOR_E_ANALISTA.permite(Perfil.ANALISTA))
                .isTrue();
        assertThat(QuemAdicionaFontes.GESTOR_E_ANALISTA.permite(Perfil.COMISSAO_TECNICA))
                .isFalse();
        for (Perfil p : Perfil.values()) {
            assertThat(QuemAdicionaFontes.TODOS.permite(p)).isTrue();
        }
        assertThat(QuemAdicionaFontes.TODOS.permite(null)).isFalse();
    }
}
