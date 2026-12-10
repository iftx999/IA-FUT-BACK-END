package br.com.gestaofutebol.alertas.whatsapp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import br.com.gestaofutebol.alertas.adaptadores.whatsapp.CanalWhatsappMeta;
import br.com.gestaofutebol.alertas.adaptadores.whatsapp.CifraDeTelefone;
import br.com.gestaofutebol.alertas.adaptadores.whatsapp.PropriedadesDoWhatsapp;
import br.com.gestaofutebol.alertas.dominio.whatsapp.CanalWhatsapp.Mensagem;
import br.com.gestaofutebol.alertas.dominio.whatsapp.FalhaNoWhatsappException;
import br.com.gestaofutebol.alertas.dominio.whatsapp.Telefone;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.json.JsonMapper;

/** Cliente da Meta contra um servidor local: nunca a API real. */
class CanalWhatsappMetaTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Mensagem MENSAGEM =
            new Mensagem(new Telefone("5585999998888"), "gf_pendurado", List.of("Caio", "Aviso."), "elenco/1");

    private HttpServer servidor;
    private final Map<String, String> recebido = new ConcurrentHashMap<>();
    private volatile int status = 200;
    private volatile String resposta = "{\"messages\":[{\"id\":\"wamid.1\"}]}";

    @BeforeEach
    void subir() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", troca -> {
            recebido.put("caminho", troca.getRequestURI().getPath());
            recebido.put("auth", String.valueOf(troca.getRequestHeaders().getFirst("Authorization")));
            recebido.put("corpo", new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] bytes = resposta.getBytes(StandardCharsets.UTF_8);
            troca.sendResponseHeaders(status, bytes.length);
            troca.getResponseBody().write(bytes);
            troca.close();
        });
        servidor.start();
    }

    @AfterEach
    void descer() {
        servidor.stop(0);
    }

    private PropriedadesDoWhatsapp propriedades(String token) {
        return new PropriedadesDoWhatsapp(
                URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + "/v27.0"),
                "123",
                token,
                "segredo",
                "verificacao",
                "x".repeat(32),
                Duration.ofSeconds(5));
    }

    private CanalWhatsappMeta canal() {
        return new CanalWhatsappMeta(propriedades("token"), JSON);
    }

    @Test
    void mandaOModeloNoFormatoDaMeta() {
        assertThat(canal().enviar(MENSAGEM)).isEqualTo("wamid.1");

        assertThat(recebido).containsEntry("caminho", "/v27.0/123/messages").containsEntry("auth", "Bearer token");
        assertThat(JSON.readTree(recebido.get("corpo"))).isEqualTo(JSON.readTree("""
                {"messaging_product":"whatsapp","recipient_type":"individual","to":"+5585999998888",
                 "type":"template","template":{"name":"gf_pendurado","language":{"code":"pt_BR"},"components":[
                   {"type":"body","parameters":[{"type":"text","text":"Caio"},{"type":"text","text":"Aviso."}]},
                   {"type":"button","sub_type":"url","index":"0","parameters":[{"type":"text","text":"elenco/1"}]}]}}
                """));
    }

    @ParameterizedTest
    @CsvSource({
        // Número sem WhatsApp e modelo inexistente: tentar de novo não adianta.
        "400, 131026, META_131026, true",
        "400, 132001, META_132001, true",
        // Limite de envio e token vencido: passam.
        "400, 131056, META_131056, false",
        "429, 130429, META_130429, false",
        "401, 190, META_190, false",
        "500, 0, HTTP_500, false"
    })
    void separaFalhaDefinitivaDePassageira(int http, int codigo, String esperado, boolean definitiva) {
        status = http;
        resposta =
                codigo == 0 ? "fora do ar" : "{\"error\":{\"code\":" + codigo + ",\"message\":\"para 5585999998888\"}}";

        var falha = catchThrowableOfType(FalhaNoWhatsappException.class, () -> canal().enviar(MENSAGEM));

        assertThat(falha.codigo()).isEqualTo(esperado);
        assertThat(falha.definitiva()).isEqualTo(definitiva);
        // A mensagem do provedor pode repetir o número.
        assertThat(falha).hasMessageNotContaining("5585");
    }

    @Test
    void semRespostaESemSegredos() {
        servidor.stop(0);
        assertThat(catchThrowableOfType(FalhaNoWhatsappException.class, () -> canal().enviar(MENSAGEM))
                        .codigo())
                .isEqualTo("SEM_RESPOSTA");
        assertThat(new CanalWhatsappMeta(propriedades(""), JSON).disponivel()).isFalse();
        assertThat(canal().disponivel()).isTrue();
    }

    @Test
    void nadaSensivelNoTexto() {
        assertThat(propriedades("token-secreto").toString()).doesNotContain("token-secreto", "segredo", "xxx");
        assertThat(MENSAGEM.toString()).doesNotContain("5585999998888", "Caio");
    }

    @Test
    void telefoneCifradoEPresoAoConsentimento() {
        CifraDeTelefone cifra = new CifraDeTelefone(propriedades("t"));
        Telefone telefone = new Telefone("5585999998888");
        UUID id = UUID.randomUUID();
        byte[] a = cifra.cifrar(telefone, id);

        assertThat(new String(a, StandardCharsets.ISO_8859_1)).doesNotContain("999998888");
        assertThat(cifra.cifrar(telefone, id)).isNotEqualTo(a);
        assertThat(cifra.abrir(a, id)).isEqualTo(telefone);
        assertThat(catchThrowableOfType(IllegalStateException.class, () -> cifra.abrir(a, UUID.randomUUID())))
                .isNotNull();
        assertThat(cifra.indice(new Telefone("558599998888"))).isEqualTo(cifra.indice(telefone));
    }
}
