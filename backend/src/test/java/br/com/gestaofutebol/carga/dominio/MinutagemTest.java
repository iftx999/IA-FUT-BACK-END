package br.com.gestaofutebol.carga.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class MinutagemTest {

    private final List<UUID> titulares =
            IntStream.range(0, 11).mapToObj(i -> UUID.randomUUID()).toList();
    private final List<UUID> reservas =
            IntStream.range(0, 7).mapToObj(i -> UUID.randomUUID()).toList();

    private Minutagem calcular(int duracao, List<Substituicao> subs, Map<UUID, Integer> expulsoes) {
        return Minutagem.calcular(titulares, reservas, duracao, subs, expulsoes, 5);
    }

    @Test
    void semSubstituicaoTitularesJogamAPartidaInteira() {
        var m = calcular(90, List.of(), Map.of());
        assertThat(m.participacoes()).hasSize(11).allSatisfy(p -> {
            assertThat(p.minutos()).isEqualTo(90);
            assertThat(p.titular()).isTrue();
        });
        assertThat(m.minutosDe(reservas.getFirst())).isZero();
    }

    @Test
    void substituicaoDivideOsMinutos() {
        var m = calcular(94, List.of(new Substituicao(60, titulares.get(9), reservas.get(0))), Map.of());
        assertThat(m.minutosDe(titulares.get(9))).isEqualTo(60);
        assertThat(m.minutosDe(reservas.get(0))).isEqualTo(34);
        assertThat(m.minutosDe(titulares.get(0))).isEqualTo(94);
        assertThat(m.participacoes()).hasSize(12);
        assertThat(m.participacoes().getLast().titular()).isFalse();
    }

    @Test
    void reservaQueEntrouPodeSerSubstituido() {
        var m = calcular(
                90,
                List.of(
                        new Substituicao(80, reservas.get(0), reservas.get(1)),
                        new Substituicao(46, titulares.get(5), reservas.get(0))));
        assertThat(m.minutosDe(titulares.get(5))).isEqualTo(46);
        assertThat(m.minutosDe(reservas.get(0))).isEqualTo(34);
        assertThat(m.minutosDe(reservas.get(1))).isEqualTo(10);
    }

    private Minutagem calcular(int duracao, List<Substituicao> subs) {
        return calcular(duracao, subs, Map.of());
    }

    @Test
    void expulsaoParaDeContarNoMinutoDoCartao() {
        var m = calcular(90, List.of(), Map.of(titulares.get(3), 38));
        assertThat(m.minutosDe(titulares.get(3))).isEqualTo(38);
        assertThat(m.participacoes()).filteredOn(Participacao::expulso).hasSize(1);
    }

    @Test
    void expulsoNaoPodeSerSubstituidoDepois() {
        assertThatThrownBy(() -> calcular(
                        90,
                        List.of(new Substituicao(70, titulares.get(3), reservas.get(0))),
                        Map.of(titulares.get(3), 38)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("não está em campo");
    }

    @Test
    void expulsaoDeQuemNaoEstaEmCampoNaoMudaNada() {
        var m = calcular(90, List.of(), Map.of(reservas.get(4), 50));
        assertThat(m.participacoes()).hasSize(11);
    }

    @Test
    void reservaQueEntraEEExpulso() {
        var m = calcular(
                90, List.of(new Substituicao(60, titulares.get(9), reservas.get(0))), Map.of(reservas.get(0), 75));
        assertThat(m.minutosDe(reservas.get(0))).isEqualTo(15);
    }

    @Test
    void recusaSubstituicoesInvalidas() {
        // Quem sai não está em campo (já saiu).
        assertThatThrownBy(() -> calcular(
                        90,
                        List.of(
                                new Substituicao(50, titulares.get(1), reservas.get(0)),
                                new Substituicao(60, titulares.get(1), reservas.get(1)))))
                .hasMessageContaining("não está em campo");
        // Quem entra não é reserva.
        assertThatThrownBy(() -> calcular(90, List.of(new Substituicao(50, titulares.get(1), UUID.randomUUID()))))
                .hasMessageContaining("reservas");
        // Reserva entrando duas vezes.
        assertThatThrownBy(() -> calcular(
                        90,
                        List.of(
                                new Substituicao(50, titulares.get(1), reservas.get(0)),
                                new Substituicao(60, titulares.get(2), reservas.get(0)))))
                .hasMessageContaining("uma vez");
        // Depois do fim.
        assertThatThrownBy(() -> calcular(90, List.of(new Substituicao(91, titulares.get(1), reservas.get(0)))))
                .hasMessageContaining("depois do fim");
        // Titular substituído não volta.
        assertThatThrownBy(() -> calcular(
                        90,
                        List.of(
                                new Substituicao(50, titulares.get(1), reservas.get(0)),
                                new Substituicao(60, reservas.get(0), titulares.get(1)))))
                .hasMessageContaining("reservas");
    }

    @Test
    void respeitaOLimiteDeSubstituicoes() {
        var seis = IntStream.range(0, 6)
                .mapToObj(i -> new Substituicao(50 + i, titulares.get(i), reservas.get(i)))
                .toList();
        assertThatThrownBy(() -> calcular(90, seis)).hasMessageContaining("no máximo 5");
    }

    @Test
    void duracaoForaDoIntervalo() {
        assertThatThrownBy(() -> calcular(0, List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> calcular(151, List.of())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void prorrogacaoContaOsCentoEVinte() {
        var m = calcular(120, List.of(new Substituicao(105, titulares.get(0), reservas.get(0))));
        assertThat(m.minutosDe(titulares.get(1))).isEqualTo(120);
        assertThat(m.minutosDe(reservas.get(0))).isEqualTo(15);
    }

    @Test
    void substituicaoNoMinutoZeroDeixaOTitularSemMinutos() {
        var m = calcular(90, List.of(new Substituicao(0, titulares.get(0), reservas.get(0))));
        assertThat(m.minutosDe(titulares.get(0))).isZero();
        assertThat(m.minutosDe(reservas.get(0))).isEqualTo(90);
    }
}
