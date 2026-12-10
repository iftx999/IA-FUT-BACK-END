package br.com.gestaofutebol.medico.dominio;

import static br.com.gestaofutebol.medico.dominio.SituacaoLesao.ATIVA;
import static br.com.gestaofutebol.medico.dominio.SituacaoLesao.EM_RETORNO;
import static br.com.gestaofutebol.medico.dominio.SituacaoLesao.LIBERADA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LesaoTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 7);
    private static final String TIPO = "Estiramento na coxa";

    private static Lesao nova() {
        return Lesao.registrar(UUID.randomUUID(), UUID.randomUUID(), TIPO, HOJE.minusDays(3), HOJE.plusDays(10), HOJE);
    }

    private static Lesao em(SituacaoLesao situacao) {
        Lesao l = nova();
        return switch (situacao) {
            case ATIVA -> l;
            case EM_RETORNO -> l.mudarPara(EM_RETORNO, HOJE);
            case LIBERADA -> l.mudarPara(LIBERADA, HOJE);
        };
    }

    @Test
    void nasceAtivaSemLiberacao() {
        Lesao l = nova();
        assertThat(l.situacao()).isEqualTo(ATIVA);
        assertThat(l.liberadaEm()).isNull();
        assertThat(l.aberta()).isTrue();
    }

    @ParameterizedTest(name = "{0} -> {1}: permitida={2}")
    @CsvSource({
        "ATIVA, EM_RETORNO, true",
        "ATIVA, LIBERADA, true",
        "EM_RETORNO, ATIVA, true",
        "EM_RETORNO, LIBERADA, true",
        "LIBERADA, ATIVA, false",
        "LIBERADA, EM_RETORNO, false",
    })
    void transicoes(SituacaoLesao de, SituacaoLesao para, boolean permitida) {
        Lesao origem = em(de);
        if (permitida) {
            assertThat(origem.mudarPara(para, HOJE).situacao()).isEqualTo(para);
        } else {
            assertThatThrownBy(() -> origem.mudarPara(para, HOJE))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageNotContaining(TIPO);
        }
    }

    @Test
    void mesmaSituacaoNaoMudaNada() {
        Lesao l = nova();
        assertThat(l.mudarPara(ATIVA, HOJE)).isSameAs(l);
    }

    @Test
    void liberarRegistraAAltaEVoltarAoRetornoLimpa() {
        Lesao liberada = nova().mudarPara(LIBERADA, HOJE);
        assertThat(liberada.liberadaEm()).isEqualTo(HOJE);
        assertThat(liberada.aberta()).isFalse();
        Lesao piorou = nova().mudarPara(EM_RETORNO, HOJE).mudarPara(ATIVA, HOJE);
        assertThat(piorou.liberadaEm()).isNull();
    }

    @Test
    void invariantesSemRepetirOConteudoClinico() {
        UUID clube = UUID.randomUUID();
        UUID atleta = UUID.randomUUID();
        assertThatThrownBy(() -> Lesao.registrar(clube, atleta, TIPO, HOJE.plusDays(1), null, HOJE))
                .hasMessage("a data da lesão não pode estar no futuro");
        assertThatThrownBy(() -> Lesao.registrar(clube, atleta, TIPO, HOJE, HOJE.minusDays(1), HOJE))
                .hasMessageContaining("previsão de retorno");
        assertThatThrownBy(() -> Lesao.registrar(clube, atleta, "  ", HOJE, null, HOJE))
                .hasMessageContaining("tipo da lesão é obrigatório");
        assertThatThrownBy(() -> Lesao.registrar(clube, atleta, "x".repeat(121), HOJE, null, HOJE))
                .hasMessageNotContaining("xxx");
    }

    @Test
    void corrigeDadosSemMudarASituacao() {
        Lesao l = nova().mudarPara(EM_RETORNO, HOJE);
        Lesao corrigida = l.comDados("Entorse no tornozelo", HOJE.minusDays(5), null, HOJE);
        assertThat(corrigida.situacao()).isEqualTo(EM_RETORNO);
        assertThat(corrigida.previsaoRetorno()).isNull();
        assertThat(corrigida.tipo()).isEqualTo("Entorse no tornozelo");
    }
}
