package br.com.gestaofutebol.disciplina.dominio;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CartoesNaPartidaTest {

    private static Cartao cartao(TipoCartao tipo) {
        return new Cartao(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                tipo,
                null,
                Instant.EPOCH);
    }

    @Test
    void aceitaAteDoisAmarelosOuAmareloEVermelho() {
        assertThatCode(() -> new CartoesNaPartida(List.of()).exigirQueAceita(TipoCartao.AMARELO))
                .doesNotThrowAnyException();
        assertThatCode(() ->
                        new CartoesNaPartida(List.of(cartao(TipoCartao.AMARELO))).exigirQueAceita(TipoCartao.AMARELO))
                .doesNotThrowAnyException();
        assertThatCode(() ->
                        new CartoesNaPartida(List.of(cartao(TipoCartao.AMARELO))).exigirQueAceita(TipoCartao.VERMELHO))
                .doesNotThrowAnyException();
    }

    @Test
    void recusaCartaoDepoisDaExpulsao() {
        var doisAmarelos = new CartoesNaPartida(List.of(cartao(TipoCartao.AMARELO), cartao(TipoCartao.AMARELO)));
        assertThatThrownBy(() -> doisAmarelos.exigirQueAceita(TipoCartao.VERMELHO))
                .hasMessageContaining("expulso");
        assertThatThrownBy(() ->
                        new CartoesNaPartida(List.of(cartao(TipoCartao.VERMELHO))).exigirQueAceita(TipoCartao.AMARELO))
                .hasMessageContaining("expulso");
    }

    @Test
    void minutoForaDoIntervaloEhRecusado() {
        assertThatThrownBy(() -> new Cartao(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        TipoCartao.AMARELO,
                        151,
                        Instant.EPOCH))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
