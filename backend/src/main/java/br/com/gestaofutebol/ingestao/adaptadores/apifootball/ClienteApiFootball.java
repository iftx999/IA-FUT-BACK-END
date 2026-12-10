package br.com.gestaofutebol.ingestao.adaptadores.apifootball;

import br.com.gestaofutebol.ingestao.dominio.ColetaRecusadaException;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Requisição HTTP à API-Football (ADR 0011), usada pelo conector (coletas) e pelo catálogo (consultas na
 * hora, T035). Erro de credencial, de plano ou de parâmetro lança {@link ColetaRecusadaException}
 * (repetir não adianta); limite de requisições, falha do servidor ou de rede lança {@link
 * IllegalStateException}. A chave nunca entra em mensagem de erro.
 */
@Component
@EnableConfigurationProperties(PropriedadesDaApiFootball.class)
public class ClienteApiFootball {

    /** Erros da API que voltam sozinhos (limite por minuto ou por dia): vale tentar de novo. */
    private static final Set<String> ERROS_PASSAGEIROS = Set.of("rateLimit", "requests");

    private final PropriedadesDaApiFootball propriedades;
    private final JsonMapper json;
    private final HttpClient http;

    public ClienteApiFootball(PropriedadesDaApiFootball propriedades, JsonMapper json) {
        this.propriedades = propriedades;
        this.json = json;
        this.http = HttpClient.newBuilder()
                .connectTimeout(propriedades.timeout())
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    /** {@code caminho} com a consulta, ex.: {@code /teams?search=Fortaleza}. Devolve o corpo da resposta. */
    public JsonNode get(String caminho) {
        if (propriedades.chave().isEmpty()) {
            throw new ColetaRecusadaException("chave da API-Football não configurada (API_FOOTBALL_CHAVE)");
        }
        HttpRequest pedido = HttpRequest.newBuilder(URI.create(propriedades.urlBase() + caminho))
                .timeout(propriedades.timeout())
                .header("x-apisports-key", propriedades.chave())
                .header("Accept", "application/json")
                .GET()
                .build();
        HttpResponse<byte[]> resposta;
        try {
            resposta = http.send(pedido, HttpResponse.BodyHandlers.ofByteArray());
        } catch (IOException e) {
            throw new IllegalStateException(
                    "API-Football indisponível: " + e.getClass().getSimpleName(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("busca na API-Football interrompida", e);
        }
        int status = resposta.statusCode();
        if (status == 429 || status >= 500) {
            throw new IllegalStateException("API-Football respondeu HTTP " + status);
        }
        if (status != 200) {
            throw new ColetaRecusadaException("API-Football recusou a requisição (HTTP " + status + ")");
        }
        JsonNode corpo;
        try {
            corpo = json.readTree(resposta.body());
        } catch (JacksonException e) {
            throw new IllegalStateException("API-Football respondeu algo que não é JSON", e);
        }
        verificarErros(corpo.path("errors"));
        return corpo;
    }

    /** A API responde 200 com {@code errors} preenchido (objeto) quando recusa; vazio é lista ou objeto vazio. */
    private static void verificarErros(JsonNode erros) {
        if (!erros.isObject() || erros.isEmpty()) {
            return;
        }
        Map<String, String> porCampo = new TreeMap<>();
        erros.properties().forEach(e -> porCampo.put(e.getKey(), e.getValue().asString()));
        String descricao = porCampo.entrySet().stream()
                .map(e -> e.getKey() + ": " + e.getValue())
                .reduce((a, b) -> a + "; " + b)
                .orElse("");
        if (porCampo.keySet().stream().anyMatch(ERROS_PASSAGEIROS::contains)) {
            throw new IllegalStateException("limite da API-Football: " + descricao);
        }
        throw new ColetaRecusadaException("API-Football recusou: " + descricao);
    }
}
