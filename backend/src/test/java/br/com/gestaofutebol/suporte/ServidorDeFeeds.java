package br.com.gestaofutebol.suporte;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Servidor HTTP local com feeds RSS e Atom ({@code src/test/resources/rss}) e respostas trocáveis por
 * caminho. Só em 127.0.0.1, liberado no perfil de teste ({@code gf.conectores.rss.hosts-liberados}).
 */
public final class ServidorDeFeeds implements AutoCloseable {

    private record Resposta(int status, String tipo, byte[] corpo) {}

    private static ServidorDeFeeds compartilhado;

    private final HttpServer servidor;
    private final Map<String, Resposta> trocadas = new ConcurrentHashMap<>();

    public static synchronized ServidorDeFeeds compartilhado() {
        if (compartilhado == null) {
            compartilhado = new ServidorDeFeeds();
        }
        return compartilhado;
    }

    public ServidorDeFeeds() {
        try {
            servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        servidor.createContext("/", troca -> {
            String caminho = troca.getRequestURI().getPath();
            Resposta r = trocadas.getOrDefault(caminho, gravada(caminho));
            troca.getResponseHeaders().add("Content-Type", r.tipo());
            troca.sendResponseHeaders(r.status(), r.corpo().length == 0 ? -1 : r.corpo().length);
            if (r.corpo().length > 0) {
                troca.getResponseBody().write(r.corpo());
            }
            troca.close();
        });
        servidor.start();
    }

    /** URL de um caminho do servidor, ex.: {@code url("/rss/noticias.xml")}. */
    public String url(String caminho) {
        return "http://127.0.0.1:" + servidor.getAddress().getPort() + caminho;
    }

    public void responder(String caminho, int status, String tipo, String corpo) {
        trocadas.put(caminho, new Resposta(status, tipo, corpo.getBytes(StandardCharsets.UTF_8)));
    }

    public void limpar() {
        trocadas.clear();
    }

    private static Resposta gravada(String caminho) {
        try (InputStream in = ServidorDeFeeds.class.getResourceAsStream(caminho)) {
            if (in == null || !caminho.startsWith("/rss/")) {
                return new Resposta(404, "text/plain", "não encontrado".getBytes(StandardCharsets.UTF_8));
            }
            return new Resposta(200, "application/rss+xml", in.readAllBytes());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void close() {
        servidor.stop(0);
    }
}
