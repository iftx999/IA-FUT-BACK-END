package br.com.gestaofutebol.medico.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class IndisponibilidadeMedicaTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 7);
    private static final UUID CLUBE = UUID.randomUUID();
    private static final UUID ATLETA = UUID.randomUUID();

    private static Lesao lesao(LocalDate previsao) {
        return Lesao.registrar(CLUBE, ATLETA, "Lesão", HOJE.minusDays(2), previsao, HOJE);
    }

    @Test
    void semLesaoEmAbertoNaoHaIndisponibilidade() {
        assertThat(IndisponibilidadeMedica.de(ATLETA, List.of())).isEmpty();
        Lesao liberada = lesao(null).mudarPara(SituacaoLesao.LIBERADA, HOJE);
        assertThat(IndisponibilidadeMedica.de(ATLETA, List.of(liberada))).isEmpty();
    }

    @Test
    void ativaPrevaleceEAPrevisaoEhAMaisTardia() {
        Lesao emRetorno = lesao(HOJE.plusDays(30)).mudarPara(SituacaoLesao.EM_RETORNO, HOJE);
        Lesao ativa = lesao(HOJE.plusDays(10));
        var i = IndisponibilidadeMedica.de(ATLETA, List.of(emRetorno, ativa)).orElseThrow();
        assertThat(i.situacao()).isEqualTo(SituacaoLesao.ATIVA);
        assertThat(i.previsaoRetorno()).isEqualTo(HOJE.plusDays(30));
    }

    @Test
    void lesaoSemPrevisaoDeixaAPrevisaoEmAberto() {
        var i = IndisponibilidadeMedica.de(ATLETA, List.of(lesao(HOJE.plusDays(5)), lesao(null)))
                .orElseThrow();
        assertThat(i.previsaoRetorno()).isNull();
    }

    @Test
    void soEmRetornoFicaEmRetorno() {
        Lesao emRetorno = lesao(HOJE.plusDays(3)).mudarPara(SituacaoLesao.EM_RETORNO, HOJE);
        assertThat(IndisponibilidadeMedica.de(ATLETA, List.of(emRetorno))
                        .orElseThrow()
                        .situacao())
                .isEqualTo(SituacaoLesao.EM_RETORNO);
    }
}
