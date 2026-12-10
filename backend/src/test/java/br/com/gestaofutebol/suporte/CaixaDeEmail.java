package br.com.gestaofutebol.suporte;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.testcontainers.containers.GenericContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Caixa de entrada do Mailpit dos testes: consulta os e-mails recebidos por destinatário. */
public class CaixaDeEmail {

    public static final int PORTA_SMTP = 1025;
    public static final int PORTA_API = 8025;

    public record Email(String assunto, String texto) {}

    private final GenericContainer<?> mailpit;
    private final HttpClient http = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();

    public CaixaDeEmail(GenericContainer<?> mailpit) {
        this.mailpit = mailpit;
    }

    public List<Email> para(String destinatario) {
        JsonNode busca =
                get("/api/v1/search?query=" + URLEncoder.encode("to:\"" + destinatario + "\"", StandardCharsets.UTF_8));
        List<Email> emails = new ArrayList<>();
        for (JsonNode m : busca.path("messages")) {
            JsonNode completo = get("/api/v1/message/" + m.path("ID").asString());
            emails.add(new Email(
                    completo.path("Subject").asString(), completo.path("Text").asString()));
        }
        return emails;
    }

    /** Espera até {@code quantos} e-mails chegarem (o despacho é assíncrono), ou devolve o que tiver. */
    public List<Email> aguardar(String destinatario, int quantos) {
        Instant limite = Instant.now().plusSeconds(10);
        List<Email> emails = para(destinatario);
        while (emails.size() < quantos && Instant.now().isBefore(limite)) {
            try {
                Thread.sleep(200);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
            emails = para(destinatario);
        }
        return emails;
    }

    private JsonNode get(String caminho) {
        URI uri = URI.create("http://" + mailpit.getHost() + ":" + mailpit.getMappedPort(PORTA_API) + caminho);
        try {
            HttpResponse<String> r = http.send(
                    HttpRequest.newBuilder(uri)
                            .timeout(Duration.ofSeconds(5))
                            .GET()
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            return json.readTree(r.body());
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
