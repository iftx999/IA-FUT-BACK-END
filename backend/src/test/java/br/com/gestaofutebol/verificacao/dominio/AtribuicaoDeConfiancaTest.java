package br.com.gestaofutebol.verificacao.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.gestaofutebol.ingestao.dominio.TipoDeFonte;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class AtribuicaoDeConfiancaTest {

    @Test
    void fonteOficialProduzFatoOficial() {
        assertThat(AtribuicaoDeConfianca.inicial(TipoDeFonte.OFICIAL)).isEqualTo(NivelDeConfianca.OFICIAL);
    }

    @ParameterizedTest
    @EnumSource(value = TipoDeFonte.class, names = "OFICIAL", mode = EnumSource.Mode.EXCLUDE)
    void qualquerOutraFonteEntraComoRumor(TipoDeFonte tipo) {
        assertThat(AtribuicaoDeConfianca.inicial(tipo)).isEqualTo(NivelDeConfianca.RUMOR);
    }

    @ParameterizedTest
    @EnumSource(TipoDeFonte.class)
    void semVerificacaoCruzadaNadaSaiConfirmadoPorVarias(TipoDeFonte tipo) {
        assertThat(AtribuicaoDeConfianca.inicial(tipo)).isNotEqualTo(NivelDeConfianca.CONFIRMADO_POR_VARIAS);
    }

    @Test
    void exigeOTipoDaFonte() {
        assertThatThrownBy(() -> AtribuicaoDeConfianca.inicial(null)).isInstanceOf(NullPointerException.class);
    }
}
