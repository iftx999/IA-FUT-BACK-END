package br.com.gestaofutebol.ia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.gestaofutebol.ia.adaptadores.http.ClienteDoServicoDeIa;
import br.com.gestaofutebol.ia.adaptadores.http.PropriedadesDoServicoDeIa;
import br.com.gestaofutebol.ia.dominio.PedidoDeExtracao;
import br.com.gestaofutebol.ia.dominio.PedidoDeRelatorio;
import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.ImageFromDockerfile;
import tools.jackson.databind.json.JsonMapper;

/**
 * O back-end chama o serviço de IA de verdade (imagem construída de {@code ia-service/}, com o LLM
 * simulado) e recebe resposta validada.
 */
class ServicoDeIaIT {

    private static final String TOKEN = "token-do-teste-de-integracao";

    private static final Path SERVICO = Path.of("..", "ia-service").toAbsolutePath();

    // Só o que a imagem usa (o .venv local não vai para o contexto do Docker).
    @SuppressWarnings("resource")
    private static final GenericContainer<?> IA = new GenericContainer<>(
                    new ImageFromDockerfile("gestao-futebol-ia-teste", false)
                            .withFileFromPath("Dockerfile", SERVICO.resolve("Dockerfile"))
                            .withFileFromPath("requirements.txt", SERVICO.resolve("requirements.txt"))
                            .withFileFromPath("pyproject.toml", SERVICO.resolve("pyproject.toml"))
                            .withFileFromPath("src", SERVICO.resolve("src"))
                            .withFileFromPath("prompts", SERVICO.resolve("prompts"))
                            .withFileFromPath("golden", SERVICO.resolve("golden")))
            .withEnv("IA_TOKEN_SERVICO", TOKEN)
            .withEnv("IA_PROVEDOR", "simulado")
            .withExposedPorts(8090)
            .waitingFor(Wait.forHttp("/saude").forStatusCode(200))
            .withStartupTimeout(Duration.ofMinutes(3));

    @BeforeAll
    static void subir() {
        IA.start();
    }

    @AfterAll
    static void descer() {
        IA.stop();
    }

    private static ClienteDoServicoDeIa cliente(String token) {
        URI url = URI.create("http://" + IA.getHost() + ":" + IA.getMappedPort(8090));
        return new ClienteDoServicoDeIa(
                new PropriedadesDoServicoDeIa(url, token, Duration.ofSeconds(30)),
                JsonMapper.builder().build());
    }

    @Test
    void saudeExtracaoERelatorioPassamPeloContrato() {
        var saude = cliente(TOKEN).saude();
        assertThat(saude.provedor()).isEqualTo("simulado");
        assertThat(saude.prompts()).containsEntry("extrair-fatos", "extrair-fatos@v2");

        var fatos = cliente(TOKEN)
                .extrairFatos(new PedidoDeExtracao(
                        "Os ingressos começam a ser vendidos amanhã.",
                        new PedidoDeExtracao.FonteDoTexto("Jornal", "IMPRENSA"),
                        null,
                        null));
        assertThat(fatos.fatos()).isEmpty();
        assertThat(fatos.versaoPrompt()).isEqualTo("extrair-fatos@v2");
        assertThat(fatos.tentativas()).isEqualTo(1);

        var relatorio = cliente(TOKEN)
                .gerarRelatorio(new PedidoDeRelatorio(
                        "Real Planalto",
                        "Rodada 20",
                        List.of(new PedidoDeRelatorio.SecaoDoPedido(
                                "CARTOES",
                                "Cartões",
                                List.of(new PedidoDeRelatorio.ItemDoDossie(
                                        "f1", "Renan suspenso.", "CONFIRMADO_OFICIAL", null))))));
        assertThat(relatorio.versaoPrompt()).isEqualTo("gerar-relatorio@v4");
    }

    @Test
    void tokenErradoERecusado() {
        assertThatThrownBy(() -> cliente("outro-token")
                        .extrairFatos(new PedidoDeExtracao(
                                "x", new PedidoDeExtracao.FonteDoTexto("J", "IMPRENSA"), null, null)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("token");
    }

    @Test
    void pedidoForaDoContratoEDevolvidoComoInvalido() {
        assertThatThrownBy(() -> cliente(TOKEN)
                        .extrairFatos(
                                new PedidoDeExtracao("x", new PedidoDeExtracao.FonteDoTexto("J", "BLOG"), null, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("fonte.tipo");
    }
}
