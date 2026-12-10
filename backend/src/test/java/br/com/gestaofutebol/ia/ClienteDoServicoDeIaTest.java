package br.com.gestaofutebol.ia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.gestaofutebol.compartilhado.adaptadores.web.FiltroDeCorrelacao;
import br.com.gestaofutebol.ia.adaptadores.http.ClienteDoServicoDeIa;
import br.com.gestaofutebol.ia.adaptadores.http.PropriedadesDoServicoDeIa;
import br.com.gestaofutebol.ia.dominio.IaIndisponivelException;
import br.com.gestaofutebol.ia.dominio.PedidoDeExplicacao;
import br.com.gestaofutebol.ia.dominio.PedidoDeExtracao;
import br.com.gestaofutebol.ia.dominio.PedidoDeRelatorio;
import br.com.gestaofutebol.ia.dominio.RespostaDaIaRejeitadaException;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import tools.jackson.databind.json.JsonMapper;

class ClienteDoServicoDeIaTest {

    private static final String TOKEN = "token-de-teste";
    private HttpServer servidor;
    private final Map<String, String> recebido = new ConcurrentHashMap<>();
    private volatile int status = 200;
    private volatile String resposta = "{}";

    @BeforeEach
    void subir() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", troca -> {
            recebido.put("caminho", troca.getRequestURI().getPath());
            recebido.put("auth", String.valueOf(troca.getRequestHeaders().getFirst("Authorization")));
            recebido.put("correlacao", String.valueOf(troca.getRequestHeaders().getFirst("X-Correlation-Id")));
            recebido.put("corpo", new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] bytes = resposta.getBytes(StandardCharsets.UTF_8);
            troca.getResponseHeaders().add("Content-Type", "application/json");
            troca.sendResponseHeaders(status, bytes.length);
            troca.getResponseBody().write(bytes);
            troca.close();
        });
        servidor.start();
    }

    @AfterEach
    void descer() {
        servidor.stop(0);
        MDC.clear();
    }

    private ClienteDoServicoDeIa cliente(String token) {
        URI url = URI.create("http://127.0.0.1:" + servidor.getAddress().getPort());
        return new ClienteDoServicoDeIa(
                new PropriedadesDoServicoDeIa(url, token, Duration.ofSeconds(5)),
                JsonMapper.builder().build());
    }

    private static PedidoDeExtracao pedido() {
        return new PedidoDeExtracao(
                "Renan Sá está suspenso.",
                new PedidoDeExtracao.FonteDoTexto("Jornal", "IMPRENSA"),
                "Real Planalto",
                Instant.parse("2026-12-09T12:00:00Z"));
    }

    @Test
    void extraiFatosComTokenCorrelacaoECorpoEmCamelCase() {
        resposta = """
                {"fatos":[{"tipo":"SUSPENSAO","atleta":"Renan Sá","time":null,"descricao":"Suspenso.",
                "trecho":"Renan Sá está suspenso","certeza":"AFIRMADO"}],
                "modelo":"claude-opus-5-5","versaoPrompt":"extrair-fatos@v1","tentativas":2}""";
        MDC.put(FiltroDeCorrelacao.CHAVE_MDC, "corr-42");

        var fatos = cliente(TOKEN).extrairFatos(pedido());

        assertThat(fatos.fatos()).singleElement().satisfies(f -> {
            assertThat(f.atleta()).isEqualTo("Renan Sá");
            assertThat(f.time()).isNull();
        });
        assertThat(fatos.versaoPrompt()).isEqualTo("extrair-fatos@v1");
        assertThat(fatos.tentativas()).isEqualTo(2);
        assertThat(recebido.get("caminho")).isEqualTo("/v1/fatos/extracoes");
        assertThat(recebido.get("auth")).isEqualTo("Bearer " + TOKEN);
        assertThat(recebido.get("correlacao")).isEqualTo("corr-42");
        assertThat(recebido.get("corpo"))
                .contains("\"timeAlvo\":\"Real Planalto\"")
                .contains("\"publicadoEm\":\"2026-12-09T12:00:00Z\"")
                .contains("\"fonte\":{\"nome\":\"Jornal\",\"tipo\":\"IMPRENSA\"}");
    }

    @Test
    void relatorio() {
        resposta = """
                {"secoes":[{"codigo":"CARTOES","paragrafos":[{"texto":"Renan suspenso.","citacoes":["f1"]}]}],
                "modelo":"simulado","versaoPrompt":"gerar-relatorio@v2","tentativas":1}""";
        var r = cliente(TOKEN)
                .gerarRelatorio(new PedidoDeRelatorio(
                        "Real Planalto",
                        null,
                        List.of(new PedidoDeRelatorio.SecaoDoPedido(
                                "CARTOES",
                                "Cartões",
                                List.of(new PedidoDeRelatorio.ItemDoDossie(
                                        "f1", "Renan suspenso.", "CONFIRMADO_OFICIAL", null))))));
        assertThat(r.secoes().getFirst().paragrafos().getFirst().citacoes()).containsExactly("f1");
        assertThat(recebido.get("caminho")).isEqualTo("/v1/relatorios");
    }

    @Test
    void explicacaoDoCenario() {
        resposta = """
                {"paragrafos":[{"texto":"Está em 5º.","citacoes":["c1"]}],
                "modelo":"simulado","versaoPrompt":"explicar-cenario@v1","tentativas":1}""";
        var e = cliente(TOKEN)
                .explicarCenario(new PedidoDeExplicacao(
                        "Alvorada", "Liga", List.of(new PedidoDeExplicacao.Item("c1", "Alvorada está em 5º."))));
        assertThat(e.paragrafos().getFirst().citacoes()).containsExactly("c1");
        assertThat(recebido.get("caminho")).isEqualTo("/v1/cenarios/explicacoes");
        assertThat(recebido.get("corpo")).contains("\"competicao\":\"Liga\"");
    }

    @Test
    void respostaRejeitadaPeloServicoNaoViraDado() {
        status = 502;
        resposta = """
                {"type":"/problemas/resposta-da-ia-rejeitada","title":"x","status":502,
                "detail":"A resposta do modelo falhou na validação em 2 tentativa(s)"}""";
        assertThatThrownBy(() -> cliente(TOKEN).extrairFatos(pedido()))
                .isInstanceOf(RespostaDaIaRejeitadaException.class)
                .hasMessageContaining("2 tentativa(s)");
    }

    @Test
    void respostaForaDoContratoERejeitada() {
        resposta = """
                {"fatos":[],"modelo":"x","versaoPrompt":"v","tentativas":1,"campoNovo":true}""";
        assertThatThrownBy(() -> cliente(TOKEN).extrairFatos(pedido()))
                .isInstanceOf(RespostaDaIaRejeitadaException.class)
                .hasMessageContaining("fora do contrato");
    }

    @Test
    void indisponivelSemTokenOuForaDoAr() {
        status = 503;
        resposta = "{\"detail\":\"RateLimitError\"}";
        assertThatThrownBy(() -> cliente(TOKEN).extrairFatos(pedido()))
                .isInstanceOf(IaIndisponivelException.class)
                .hasMessageContaining("503");
        assertThatThrownBy(() -> cliente("").extrairFatos(pedido()))
                .isInstanceOf(IaIndisponivelException.class)
                .hasMessageContaining("IA_TOKEN_SERVICO");
        servidor.stop(0);
        assertThatThrownBy(() -> cliente(TOKEN).saude()).isInstanceOf(IaIndisponivelException.class);
    }

    @Test
    void tokenRecusadoNaoApareceNaMensagem() {
        status = 401;
        resposta = "{\"detail\":\"token de serviço ausente ou inválido\"}";
        assertThatThrownBy(() -> cliente(TOKEN).extrairFatos(pedido()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageNotContaining(TOKEN);
    }

    @Test
    void pedidoValidaOTexto() {
        var fonte = new PedidoDeExtracao.FonteDoTexto("J", "IMPRENSA");
        assertThatThrownBy(() -> new PedidoDeExtracao(" ", fonte, null, null)).hasMessageContaining("vazio");
        assertThatThrownBy(() -> new PedidoDeExtracao("x".repeat(20_001), fonte, null, null))
                .hasMessageContaining("20000");
    }
}
