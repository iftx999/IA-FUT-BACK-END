package br.com.gestaofutebol.ingestao.adaptadores.apifootball;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Servidor HTTP local que responde como a API-Football, com as respostas reais gravadas da Série A
 * 2024 ({@code src/test/resources/api-football}): a temporada, a classificação e os detalhes dos 10
 * jogos da rodada 38; e o elenco do Fortaleza EC (o atual, gravado em dez/2026, e os atletas de 2024). Registra cada requisição (caminho, consulta e chave recebida).
 */
public final class ServidorDaApiFootball implements AutoCloseable {

    public static final String CHAVE = "chave-de-teste";
    /** Início dos 10 jogos da rodada 38 (08/12/2024 16:00 em Brasília). */
    public static final long INICIO_DA_RODADA_38 = 1733684400L;

    public record Requisicao(String caminho, String consulta, String chave) {}

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final HttpServer servidor;
    private final List<Requisicao> requisicoes = new CopyOnWriteArrayList<>();
    /** Resposta trocada para um caminho+consulta (status e corpo), em vez da gravada. */
    private final Map<String, Resposta> trocadas = new ConcurrentHashMap<>();

    private record Resposta(int status, String corpo) {}

    private static ServidorDaApiFootball compartilhado;

    /** Um servidor para todos os testes de integração (o contexto do Spring aponta para ele). */
    public static synchronized ServidorDaApiFootball compartilhado() {
        if (compartilhado == null) {
            compartilhado = new ServidorDaApiFootball();
        }
        return compartilhado;
    }

    public ServidorDaApiFootball() {
        try {
            servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        servidor.createContext("/", troca -> {
            URI uri = troca.getRequestURI();
            String consulta = uri.getRawQuery() == null ? "" : uri.getRawQuery();
            requisicoes.add(new Requisicao(
                    uri.getPath(), consulta, troca.getRequestHeaders().getFirst("x-apisports-key")));
            Resposta r = trocadas.getOrDefault(uri.getPath() + "?" + consulta, gravada(uri.getPath(), consulta));
            byte[] corpo = r.corpo().getBytes(StandardCharsets.UTF_8);
            troca.getResponseHeaders().add("Content-Type", "application/json");
            troca.sendResponseHeaders(r.status(), corpo.length);
            troca.getResponseBody().write(corpo);
            troca.close();
        });
        servidor.start();
    }

    public String url() {
        return "http://127.0.0.1:" + servidor.getAddress().getPort();
    }

    public List<Requisicao> requisicoes() {
        return List.copyOf(requisicoes);
    }

    public void limpar() {
        requisicoes.clear();
        trocadas.clear();
    }

    /** Faz {@code caminhoEConsulta} (ex.: "/standings?league=71&season=2024") responder outra coisa. */
    public void responder(String caminhoEConsulta, int status, String corpo) {
        trocadas.put(caminhoEConsulta, new Resposta(status, corpo));
    }

    private static Resposta gravada(String caminho, String consulta) {
        if (caminho.equals("/teams") && consulta.equals("search=Fortaleza")) {
            return new Resposta(200, recurso("catalogo/busca-fortaleza.json"));
        }
        if (caminho.equals("/leagues") && consulta.equals("team=154&season=2024")) {
            return new Resposta(200, recurso("catalogo/ligas-fortaleza-2024.json"));
        }
        if (caminho.equals("/fixtures") && consulta.equals("league=609&season=2024&team=154")) {
            return new Resposta(200, recurso("catalogo/cearense-fortaleza-2024.json"));
        }
        if (caminho.equals("/fixtures") && consulta.startsWith("league=71&season=2024&team=")) {
            // A API filtra os jogos da temporada pela equipe; aqui, a partir da temporada gravada.
            String equipe = consulta.substring(consulta.lastIndexOf('=') + 1);
            JsonNode temporada = JSON.readTree(recurso("serie-a-2024.json"));
            ArrayNode daEquipe = JSON.createArrayNode();
            temporada.path("response").forEach(j -> {
                if (j.path("teams").path("home").path("id").asString().equals(equipe)
                        || j.path("teams").path("away").path("id").asString().equals(equipe)) {
                    daEquipe.add(j);
                }
            });
            ObjectNode corpo = JSON.createObjectNode();
            corpo.put("get", "fixtures");
            corpo.putArray("errors");
            corpo.put("results", daEquipe.size());
            corpo.set("response", daEquipe);
            return new Resposta(200, JSON.writeValueAsString(corpo));
        }
        if (caminho.equals("/players/squads") && consulta.equals("team=154")) {
            return new Resposta(200, recurso("elenco/elenco-fortaleza.json"));
        }
        if (caminho.equals("/players") && consulta.startsWith("team=154&season=2024")) {
            // Plano grátis: 3 páginas de 20; a 4ª vem recusada (HTTP 200 com "errors"), como a API faz.
            String pagina = consulta.contains("&page=") ? consulta.substring(consulta.indexOf("&page=") + 6) : "1";
            return new Resposta(
                    200,
                    pagina.equals("4")
                            ? recurso("elenco/jogadores-fortaleza-2024-pagina-4-limite-do-plano.json")
                            : recurso("elenco/jogadores-fortaleza-2024-pagina-" + pagina + ".json"));
        }
        if (caminho.equals("/players") && consulta.startsWith("team=154&season=")) {
            // Temporada fora do plano grátis (só 2022 a 2024).
            return new Resposta(200, recurso("elenco/jogadores-fortaleza-2026-fora-do-plano.json"));
        }
        if (caminho.equals("/leagues") || caminho.equals("/teams")) {
            return new Resposta(200, "{\"errors\":[],\"results\":0,\"response\":[]}");
        }
        if (caminho.equals("/fixtures") && consulta.equals("league=71&season=2024")) {
            return new Resposta(200, recurso("serie-a-2024.json"));
        }
        if (caminho.equals("/standings") && consulta.equals("league=71&season=2024")) {
            return new Resposta(200, recurso("classificacao-serie-a-2024.json"));
        }
        if (caminho.equals("/fixtures") && (consulta.startsWith("id=") || consulta.startsWith("ids="))) {
            // Lote ou individual: a lista dos jogos, cada um como na consulta individual. Jogo sem
            // detalhe gravado volta sem nada, como a API faz com id inexistente.
            ArrayNode jogos = JSON.createArrayNode();
            for (String id : consulta.substring(consulta.indexOf('=') + 1).split("-")) {
                if (ServidorDaApiFootball.class.getResource("/api-football/detalhes/jogo-" + id + ".json") != null) {
                    JSON.readTree(recurso("detalhes/jogo-" + id + ".json"))
                            .path("response")
                            .forEach(jogos::add);
                }
            }
            ObjectNode corpo = JSON.createObjectNode();
            corpo.put("get", "fixtures");
            corpo.putArray("errors");
            corpo.put("results", jogos.size());
            corpo.set("response", jogos);
            return new Resposta(200, JSON.writeValueAsString(corpo));
        }
        return new Resposta(404, "{\"message\":\"não gravado\"}");
    }

    public static String recurso(String nome) {
        try (InputStream in = ServidorDaApiFootball.class.getResourceAsStream("/api-football/" + nome)) {
            if (in == null) {
                throw new IllegalArgumentException("resposta não gravada: " + nome);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void close() {
        servidor.stop(0);
    }
}
