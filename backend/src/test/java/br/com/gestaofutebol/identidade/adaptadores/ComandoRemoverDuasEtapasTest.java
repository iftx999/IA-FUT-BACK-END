package br.com.gestaofutebol.identidade.adaptadores;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;

class ComandoRemoverDuasEtapasTest {

    private final ByteArrayOutputStream saida = new ByteArrayOutputStream();

    @Test
    void removeEDizOQueAconteceu() {
        assertThat(executar("ana@x.com"::equals, "--email=ana@x.com")).isZero();
        assertThat(saida.toString(StandardCharsets.UTF_8)).contains("removida");
        assertThat(executar(email -> false, "--email=ana@x.com")).isEqualTo(1);
        assertThat(executar(
                        email -> {
                            throw new IllegalStateException("Usuário não encontrado.");
                        },
                        "--email=ana@x.com"))
                .isEqualTo(1);
        assertThat(saida.toString(StandardCharsets.UTF_8)).contains("Nada mudou. Usuário não encontrado.");
    }

    @Test
    void argumentoErradoNemSobeAAplicacao() {
        for (String[] args : new String[][] {{}, {"--email="}, {"ana@x.com"}, {"--email=a@b.c", "--outra=1"}}) {
            assertThat(executar(
                            email -> {
                                throw new AssertionError("não devia chamar");
                            },
                            args))
                    .isEqualTo(2);
        }
        assertThat(saida.toString(StandardCharsets.UTF_8)).contains("Uso: remover-duas-etapas");
    }

    private int executar(Predicate<String> remocao, String... args) {
        PrintStream tela = new PrintStream(saida, true, StandardCharsets.UTF_8);
        return ComandoRemoverDuasEtapas.executar(args, tela, tela, remocao);
    }
}
