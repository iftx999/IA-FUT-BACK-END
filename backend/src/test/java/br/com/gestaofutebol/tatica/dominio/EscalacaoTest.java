package br.com.gestaofutebol.tatica.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class EscalacaoTest {

    private static final Instant AGORA = Instant.parse("2026-12-07T12:00:00Z");
    private static final Limites LIMITES = new Limites(3, 2);
    private static final Formacao F433 = new Formacao(
            "4-3-3",
            "4-3-3",
            IntStream.range(0, 11)
                    .mapToObj(i -> new Vaga("V" + i, i * 9, i * 9))
                    .toList());

    private static List<UUID> atletas(int n) {
        return IntStream.range(0, n).mapToObj(i -> UUID.randomUUID()).toList();
    }

    private static Escalacao montar(List<UUID> titulares, List<UUID> reservas) {
        return Escalacao.montar(
                null,
                UUID.randomUUID(),
                UUID.randomUUID(),
                Versao.A,
                true,
                F433,
                titulares,
                reservas,
                Desenho.VAZIO,
                LIMITES,
                AGORA);
    }

    private static Escalacao desenhar(List<UUID> titulares, List<UUID> reservas, List<Seta> setas) {
        return Escalacao.montar(
                null,
                UUID.randomUUID(),
                UUID.randomUUID(),
                Versao.B,
                false,
                F433,
                titulares,
                reservas,
                new Desenho(Map.of(2, new Ponto(33.333, 50)), setas),
                LIMITES,
                AGORA);
    }

    @Test
    void guardaPosicaoLivreESetasDosTitulares() {
        List<UUID> titulares = atletas(11);
        Seta seta = new Seta(titulares.get(1), Seta.Funcao.APOIO, new Ponto(85, 80));
        Escalacao e = desenhar(titulares, List.of(), List.of(seta, seta));
        assertThat(e.versao()).isEqualTo(Versao.B);
        assertThat(e.desenho().posicoes()).containsExactly(Map.entry(2, new Ponto(33.33, 50)));
        assertThat(e.desenho().setas()).containsExactly(seta, seta);
    }

    @Test
    void recusaSetaDeQuemNaoETitularEAcimaDoLimite() {
        List<UUID> titulares = atletas(11);
        List<UUID> banco = atletas(1);
        Seta doBanco = new Seta(banco.getFirst(), Seta.Funcao.MARCACAO, new Ponto(50, 50));
        assertThatThrownBy(() -> desenhar(titulares, banco, List.of(doBanco))).hasMessageContaining("não é titular");
        Seta seta = new Seta(titulares.getFirst(), Seta.Funcao.DESLOCAMENTO, new Ponto(50, 50));
        assertThatThrownBy(() -> desenhar(titulares, banco, List.of(seta, seta, seta)))
                .hasMessageContaining("no máximo 2 setas");
    }

    @Test
    void normalizaAsCoordenadasDoCampo() {
        assertThat(new Ponto(0, 100)).isEqualTo(new Ponto(0.001, 99.999));
        assertThat(new Ponto(12.345, 67.891)).isEqualTo(new Ponto(12.35, 67.89));
        for (double fora : new double[] {-0.01, 100.01, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThatThrownBy(() -> new Ponto(fora, 50)).hasMessageContaining("entre 0 e 100");
            assertThatThrownBy(() -> new Ponto(50, fora)).hasMessageContaining("entre 0 e 100");
        }
        Map<Integer, Ponto> vagaInexistente = Map.of(11, new Ponto(1, 1));
        assertThatThrownBy(() -> new Desenho(vagaInexistente, List.of())).hasMessageContaining("não existe");
    }

    @Test
    void montaComOnzeTitularesEReservasNaOrdem() {
        List<UUID> titulares = atletas(11);
        List<UUID> reservas = atletas(3);
        Escalacao e = montar(titulares, reservas);
        assertThat(e.formacao()).isEqualTo("4-3-3");
        assertThat(e.titulares()).containsExactlyElementsOf(titulares);
        assertThat(e.reservas()).containsExactlyElementsOf(reservas);
        assertThat(e.atletas()).hasSize(14);
    }

    @Test
    void exigeOnzeTitulares() {
        assertThatThrownBy(() -> montar(atletas(10), List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("11 titulares");
        List<UUID> comVazio = new ArrayList<>(atletas(10));
        comVazio.add(null);
        assertThatThrownBy(() -> montar(comVazio, List.of())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void naoAceitaAtletaRepetidoNemEntreTitularEReserva() {
        List<UUID> titulares = new ArrayList<>(atletas(10));
        titulares.add(titulares.getFirst());
        assertThatThrownBy(() -> montar(titulares, List.of())).hasMessageContaining("repetido");
        List<UUID> onze = atletas(11);
        assertThatThrownBy(() -> montar(onze, List.of(onze.get(3)))).hasMessageContaining("repetido");
    }

    @Test
    void respeitaOLimiteDeReservasConfigurado() {
        assertThatThrownBy(() -> montar(atletas(11), atletas(4))).hasMessageContaining("no máximo 3 reservas");
    }

    @Test
    void mantemOIdAoSubstituir() {
        UUID id = UUID.randomUUID();
        Escalacao e = Escalacao.montar(
                id,
                UUID.randomUUID(),
                UUID.randomUUID(),
                Versao.A,
                true,
                F433,
                atletas(11),
                List.of(),
                Desenho.VAZIO,
                LIMITES,
                AGORA);
        assertThat(e.id()).isEqualTo(id);
    }

    @Test
    void formacaoPrecisaDeOnzeVagasValidas() {
        assertThatThrownBy(() -> new Formacao("x", "x", List.of(new Vaga("GOL", 50, 5))))
                .hasMessageContaining("11 vagas");
        assertThatThrownBy(() -> new Vaga("GOL", 120, 5)).hasMessageContaining("entre 0 e 100");
    }
}
