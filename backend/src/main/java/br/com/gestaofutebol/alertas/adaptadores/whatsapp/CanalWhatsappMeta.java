package br.com.gestaofutebol.alertas.adaptadores.whatsapp;

import br.com.gestaofutebol.alertas.dominio.whatsapp.CanalWhatsapp;
import br.com.gestaofutebol.alertas.dominio.whatsapp.FalhaNoWhatsappException;
import br.com.gestaofutebol.alertas.dominio.whatsapp.ModeloDeMensagem;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * WhatsApp pela API oficial da Meta (Cloud API, ADR 0016): só mensagens de modelo aprovado. O corpo do
 * erro do provedor não vai para log nem registro (pode repetir o número): só o código.
 */
@Component
@EnableConfigurationProperties(PropriedadesDoWhatsapp.class)
public class CanalWhatsappMeta implements CanalWhatsapp {

    /**
     * Erros passageiros que a Meta devolve com HTTP 400: limite de envio, limite por destinatário, conta em
     * manutenção, serviço fora do ar e erro desconhecido.
     */
    private static final Set<Integer> PASSAGEIROS = Set.of(4, 80007, 130429, 131000, 131016, 131048, 131056, 131057);

    private final PropriedadesDoWhatsapp propriedades;
    private final JsonMapper json;
    private final HttpClient http;

    public CanalWhatsappMeta(PropriedadesDoWhatsapp propriedades, JsonMapper json) {
        this.propriedades = propriedades;
        this.json = json;
        this.http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(propriedades.timeout())
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    @Override
    public boolean disponivel() {
        return propriedades.completas();
    }

    @Override
    public String enviar(Mensagem mensagem) {
        if (!disponivel()) {
            throw new FalhaNoWhatsappException("CANAL_DESLIGADO", false);
        }
        HttpRequest pedido = HttpRequest.newBuilder(
                        URI.create(propriedades.url() + "/" + propriedades.numeroId() + "/messages"))
                .timeout(propriedades.timeout())
                .header("Authorization", "Bearer " + propriedades.token())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(corpo(mensagem))))
                .build();
        HttpResponse<byte[]> resposta;
        try {
            resposta = http.send(pedido, HttpResponse.BodyHandlers.ofByteArray());
        } catch (IOException e) {
            throw new FalhaNoWhatsappException("SEM_RESPOSTA", false);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FalhaNoWhatsappException("INTERROMPIDO", false);
        }
        JsonNode corpo = ler(resposta.body());
        if (resposta.statusCode() == 200) {
            String id = corpo.path("messages").path(0).path("id").asString("");
            if (id.isBlank()) {
                // Aceitou mas não disse o id: tentar de novo duplicaria a mensagem.
                throw new FalhaNoWhatsappException("SEM_IDENTIFICADOR", true);
            }
            return id;
        }
        int codigo = corpo.path("error").path("code").asInt(0);
        throw new FalhaNoWhatsappException(
                codigo == 0 ? "HTTP_" + resposta.statusCode() : "META_" + codigo,
                // 401 e 403 (token vencido) são do ambiente: a mensagem espera a correção.
                resposta.statusCode() == 400 && !PASSAGEIROS.contains(codigo));
    }

    private static Map<String, Object> corpo(Mensagem m) {
        List<Map<String, Object>> componentes = new ArrayList<>();
        componentes.add(Map.of("type", "body", "parameters", textos(m.parametros())));
        if (m.botao() != null) {
            componentes.add(Map.of(
                    "type", "button", "sub_type", "url", "index", "0", "parameters", textos(List.of(m.botao()))));
        }
        return Map.of(
                "messaging_product",
                "whatsapp",
                "recipient_type",
                "individual",
                "to",
                "+" + m.para().numero(),
                "type",
                "template",
                "template",
                Map.of(
                        "name",
                        m.modelo(),
                        "language",
                        Map.of("code", ModeloDeMensagem.IDIOMA),
                        "components",
                        componentes));
    }

    private static List<Map<String, String>> textos(List<String> valores) {
        return valores.stream().map(v -> Map.of("type", "text", "text", v)).toList();
    }

    private JsonNode ler(byte[] corpo) {
        try {
            return json.readTree(corpo);
        } catch (JacksonException e) {
            return json.createObjectNode();
        }
    }
}
