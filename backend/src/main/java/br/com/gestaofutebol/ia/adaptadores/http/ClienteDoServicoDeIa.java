package br.com.gestaofutebol.ia.adaptadores.http;

import br.com.gestaofutebol.compartilhado.adaptadores.web.FiltroDeCorrelacao;
import br.com.gestaofutebol.ia.dominio.ExplicacaoRedigida;
import br.com.gestaofutebol.ia.dominio.FatosExtraidos;
import br.com.gestaofutebol.ia.dominio.IaIndisponivelException;
import br.com.gestaofutebol.ia.dominio.PedidoDeExplicacao;
import br.com.gestaofutebol.ia.dominio.PedidoDeExtracao;
import br.com.gestaofutebol.ia.dominio.PedidoDeRelatorio;
import br.com.gestaofutebol.ia.dominio.RelatorioRedigido;
import br.com.gestaofutebol.ia.dominio.RespostaDaIaRejeitadaException;
import br.com.gestaofutebol.ia.dominio.SaudeDaIa;
import br.com.gestaofutebol.ia.dominio.ServicoDeIa;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.slf4j.MDC;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Cliente HTTP do serviço de IA (contrato em {@code docs/api/ia-service.openapi.json}). Manda o token de
 * serviço e o identificador de correlação; campo desconhecido na resposta é erro de contrato.
 */
@Component
@EnableConfigurationProperties(PropriedadesDoServicoDeIa.class)
public class ClienteDoServicoDeIa implements ServicoDeIa {

    static final String EXTRACOES = "/v1/fatos/extracoes";
    static final String RELATORIOS = "/v1/relatorios";
    static final String EXPLICACOES = "/v1/cenarios/explicacoes";
    static final String SAUDE = "/saude";

    private final PropriedadesDoServicoDeIa propriedades;
    private final JsonMapper json;
    private final HttpClient http;

    public ClienteDoServicoDeIa(PropriedadesDoServicoDeIa propriedades, JsonMapper json) {
        this.propriedades = propriedades;
        this.json = json.rebuild()
                .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .build();
        // HTTP/1.1: o pedido de upgrade para h2c faz o uvicorn descartar o corpo do POST.
        this.http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(propriedades.timeout())
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    @Override
    public FatosExtraidos extrairFatos(PedidoDeExtracao pedido) {
        return ler(enviar(post(EXTRACOES, pedido)), FatosExtraidos.class);
    }

    @Override
    public RelatorioRedigido gerarRelatorio(PedidoDeRelatorio pedido) {
        return ler(enviar(post(RELATORIOS, pedido)), RelatorioRedigido.class);
    }

    @Override
    public ExplicacaoRedigida explicarCenario(PedidoDeExplicacao pedido) {
        return ler(enviar(post(EXPLICACOES, pedido)), ExplicacaoRedigida.class);
    }

    @Override
    public SaudeDaIa saude() {
        HttpRequest pedido = base(SAUDE).GET().build();
        return ler(enviar(pedido), SaudeDaIa.class);
    }

    private HttpRequest post(String caminho, Object corpo) {
        if (propriedades.token().isEmpty()) {
            throw new IaIndisponivelException("token do serviço de IA não configurado (IA_TOKEN_SERVICO)");
        }
        byte[] bytes;
        try {
            bytes = json.writeValueAsBytes(corpo);
        } catch (JacksonException e) {
            throw new IllegalStateException("pedido ao serviço de IA não serializável", e);
        }
        return base(caminho)
                .header("Authorization", "Bearer " + propriedades.token())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(bytes))
                .build();
    }

    private HttpRequest.Builder base(String caminho) {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(propriedades.url() + caminho))
                .timeout(propriedades.timeout())
                .header("Accept", "application/json");
        String correlacao = MDC.get(FiltroDeCorrelacao.CHAVE_MDC);
        if (correlacao != null && correlacao.matches("[A-Za-z0-9._\\-]{1,64}")) {
            b.header(FiltroDeCorrelacao.CABECALHO, correlacao);
        }
        return b;
    }

    private HttpResponse<byte[]> enviar(HttpRequest pedido) {
        HttpResponse<byte[]> resposta;
        try {
            resposta = http.send(pedido, HttpResponse.BodyHandlers.ofByteArray());
        } catch (IOException e) {
            throw new IaIndisponivelException(
                    "serviço de IA indisponível: " + e.getClass().getSimpleName(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IaIndisponivelException("chamada ao serviço de IA interrompida", e);
        }
        int status = resposta.statusCode();
        if (status == 200) {
            return resposta;
        }
        String detalhe = detalhe(resposta.body());
        if (status == 502) {
            throw new RespostaDaIaRejeitadaException(detalhe);
        }
        if (status == 401) {
            throw new IllegalStateException("serviço de IA recusou o token (IA_TOKEN_SERVICO)");
        }
        if (status == 400) {
            throw new IllegalArgumentException("pedido inválido para o serviço de IA: " + detalhe);
        }
        throw new IaIndisponivelException("serviço de IA respondeu HTTP " + status + ": " + detalhe);
    }

    private <T> T ler(HttpResponse<byte[]> resposta, Class<T> tipo) {
        try {
            return json.readValue(resposta.body(), tipo);
        } catch (JacksonException e) {
            throw new RespostaDaIaRejeitadaException("resposta do serviço de IA fora do contrato: "
                    + e.getClass().getSimpleName());
        }
    }

    private String detalhe(byte[] corpo) {
        try {
            JsonNode no = json.readTree(corpo);
            String texto = no.path("detail").asString("");
            return texto.isBlank() ? "sem detalhe" : texto;
        } catch (JacksonException e) {
            return "sem detalhe";
        }
    }
}
