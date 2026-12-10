package br.com.gestaofutebol.elenco.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AtletaTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 3, 10);
    private static final UUID CLUBE = UUID.randomUUID();

    private Atleta novo(String nome, LocalDate nascimento) {
        return Atleta.novo(CLUBE, nome, Posicao.VOLANTE, nascimento, HOJE);
    }

    @Test
    void nasceAtivoComNomeLimpo() {
        Atleta a = novo("  João   Pedro  ", LocalDate.of(2001, 1, 1));
        assertThat(a.ativo()).isTrue();
        assertThat(a.nome()).isEqualTo("João Pedro");
        assertThat(a.clubeId()).isEqualTo(CLUBE);
    }

    @ParameterizedTest
    @CsvSource({"João Pedro,joao pedro", "ÁLVARO  Gonçalves,alvaro goncalves", "Müller,muller", "'  ',''"})
    void normalizaParaBusca(String entrada, String esperado) {
        assertThat(Atleta.normalizarParaBusca(entrada)).isEqualTo(esperado);
    }

    @Test
    void recusaNascimentoHojeOuNoFuturoENomeInvalido() {
        assertThatThrownBy(() -> novo("A", HOJE)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> novo("A", HOJE.plusDays(1))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> novo(" ", LocalDate.of(2000, 1, 1))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> novo("x".repeat(121), LocalDate.of(2000, 1, 1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void inativarEReativarPreservamOsDados() {
        Atleta a = novo("Ana", LocalDate.of(2000, 1, 1));
        Atleta inativo = a.inativado();
        assertThat(inativo.ativo()).isFalse();
        assertThat(inativo).usingRecursiveComparison().ignoringFields("ativo").isEqualTo(a);
        assertThat(inativo.reativado()).isEqualTo(a);
    }

    @Test
    void edicaoMantemIdClubeESituacao() {
        Atleta a = novo("Ana", LocalDate.of(2000, 1, 1)).inativado();
        Atleta editado = a.comDados("Bia", Posicao.GOLEIRO, LocalDate.of(1999, 2, 2), HOJE);
        assertThat(editado.id()).isEqualTo(a.id());
        assertThat(editado.clubeId()).isEqualTo(CLUBE);
        assertThat(editado.ativo()).isFalse();
        assertThat(editado.posicao()).isEqualTo(Posicao.GOLEIRO);
    }
}
