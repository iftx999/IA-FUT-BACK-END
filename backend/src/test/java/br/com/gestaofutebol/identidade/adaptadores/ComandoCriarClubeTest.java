package br.com.gestaofutebol.identidade.adaptadores;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.gestaofutebol.clube.dominio.Serie;
import br.com.gestaofutebol.identidade.aplicacao.CadastroDeClube.ClubeCriado;
import br.com.gestaofutebol.identidade.aplicacao.CadastroDeClube.Pedido;
import br.com.gestaofutebol.identidade.aplicacao.LinksDeSenha.Link;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ComandoCriarClubeTest {

    private static final String[] COMPLETO = {"--time=Fortaleza", "--serie=a", "--gestor=Ana Lima", "--email=ana@x.com"
    };

    private final ByteArrayOutputStream saida = new ByteArrayOutputStream();
    private final ByteArrayOutputStream erro = new ByteArrayOutputStream();

    @Test
    void criaEMostraOLink() {
        Pedido[] recebido = new Pedido[1];
        int codigo = executar(COMPLETO, pedido -> {
            recebido[0] = pedido;
            return new ClubeCriado(UUID.randomUUID(), "Fortaleza", new Link("http://x/#abc", Duration.ofDays(3)), true);
        });
        assertThat(codigo).isZero();
        assertThat(recebido[0]).isEqualTo(new Pedido("Fortaleza", null, null, Serie.A, "Ana Lima", "ana@x.com"));
        assertThat(texto(saida)).contains("Convite enviado", "http://x/#abc");
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "--time=F --serie=A --gestor=Ana|Falta --email",
                "--time= --serie=A --gestor=Ana --email=a@b.c|Falta --time",
                "--time=F --serie=C --gestor=Ana --email=a@b.c|A série deve ser A ou B",
                "--time=F --serie=A --gestor=Ana --email=ana|e-mail do gestor não é válido",
                "--senha=x|Opção desconhecida: --senha=x",
                "Fortaleza|Opção desconhecida: Fortaleza"
            })
    void argumentoErradoNemSobeAAplicacao(String linha, String mensagem) {
        int codigo = executar(linha.split(" "), pedido -> {
            throw new AssertionError("não devia chamar");
        });
        assertThat(codigo).isEqualTo(2);
        assertThat(texto(erro)).contains(mensagem).contains("Uso:");
    }

    @Test
    void recusaDizQueNadaFoiCriado() {
        int codigo = executar(COMPLETO, pedido -> {
            throw new IllegalArgumentException("O time não está no cadastro.");
        });
        assertThat(codigo).isEqualTo(1);
        assertThat(texto(erro)).contains("Nada foi criado. O time não está no cadastro.");
    }

    private int executar(String[] args, Function<Pedido, ClubeCriado> cadastro) {
        return ComandoCriarClube.executar(
                args,
                new PrintStream(saida, true, StandardCharsets.UTF_8),
                new PrintStream(erro, true, StandardCharsets.UTF_8),
                cadastro);
    }

    private static String texto(ByteArrayOutputStream fluxo) {
        return fluxo.toString(StandardCharsets.UTF_8);
    }
}
