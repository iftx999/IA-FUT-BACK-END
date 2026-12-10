package br.com.gestaofutebol.medico.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TratamentoTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 7);
    private final Lesao lesao =
            Lesao.registrar(UUID.randomUUID(), UUID.randomUUID(), "Lesão muscular", HOJE.minusDays(5), null, HOJE);

    @Test
    void iniciaNaLesaoEEncerraComFim() {
        Tratamento t = Tratamento.iniciar(lesao, " Fisioterapia ", HOJE.minusDays(4), null, " Dra. Ana ");
        assertThat(t.emAndamento()).isTrue();
        assertThat(t.protocolo()).isEqualTo("Fisioterapia");
        assertThat(t.responsavel()).isEqualTo("Dra. Ana");
        assertThat(t.clubeId()).isEqualTo(lesao.clubeId());
        Tratamento encerrado = t.comDados(lesao, t.protocolo(), t.inicio(), HOJE, t.responsavel());
        assertThat(encerrado.emAndamento()).isFalse();
        assertThat(encerrado.id()).isEqualTo(t.id());
    }

    @Test
    void recusaPeriodoInvalidoECamposVazios() {
        assertThatThrownBy(() -> Tratamento.iniciar(lesao, "Gelo", HOJE.minusDays(6), null, "Dr. B"))
                .hasMessage("o tratamento não pode começar antes da lesão");
        assertThatThrownBy(() -> Tratamento.iniciar(lesao, "Gelo", HOJE, HOJE.minusDays(1), "Dr. B"))
                .hasMessage("o fim do tratamento não pode ser anterior ao início");
        assertThatThrownBy(() -> Tratamento.iniciar(lesao, "", HOJE, null, "Dr. B"))
                .hasMessageContaining("protocolo");
        assertThatThrownBy(() -> Tratamento.iniciar(lesao, "Gelo", HOJE, null, " "))
                .hasMessageContaining("responsável");
    }
}
