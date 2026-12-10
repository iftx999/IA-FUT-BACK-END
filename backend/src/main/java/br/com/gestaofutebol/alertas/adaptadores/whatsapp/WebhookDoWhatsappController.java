package br.com.gestaofutebol.alertas.adaptadores.whatsapp;

import br.com.gestaofutebol.alertas.aplicacao.RetornosDoWhatsapp;
import br.com.gestaofutebol.alertas.dominio.whatsapp.SituacaoDoEnvio;
import br.com.gestaofutebol.alertas.dominio.whatsapp.Telefone;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Retornos da Meta: entrega, leitura, falha e a resposta "SAIR". Rota pública (a Meta não tem login), então
 * tudo depende da assinatura: sem ela, nada é lido. Outras mensagens do usuário são ignoradas e não são
 * guardadas (conversa está fora do escopo da T031).
 */
@RestController
@RequestMapping("/api/v1/whatsapp/webhook")
@Hidden
class WebhookDoWhatsappController {

    private static final Logger LOG = LoggerFactory.getLogger(WebhookDoWhatsappController.class);
    private static final String PREFIXO = "sha256=";
    /** A rota é pública: não lê corpo sem limite antes de conferir a assinatura. */
    private static final int TAMANHO_MAXIMO = 3 * 1024 * 1024;

    private final PropriedadesDoWhatsapp propriedades;
    private final RetornosDoWhatsapp retornos;
    private final JsonMapper json;

    WebhookDoWhatsappController(PropriedadesDoWhatsapp propriedades, RetornosDoWhatsapp retornos, JsonMapper json) {
        this.propriedades = propriedades;
        this.retornos = retornos;
        this.json = json;
    }

    /** Cadastro do webhook: a Meta confere se a rota conhece o token combinado. */
    @GetMapping(produces = MediaType.TEXT_PLAIN_VALUE)
    ResponseEntity<String> verificar(
            @RequestParam("hub.mode") String modo,
            @RequestParam("hub.verify_token") String token,
            @RequestParam("hub.challenge") String desafio) {
        boolean confere = propriedades.completas()
                && "subscribe".equals(modo)
                && iguais(propriedades.tokenDeVerificacao(), token)
                && desafio.matches("[A-Za-z0-9_\\-]{1,200}");
        return confere
                ? ResponseEntity.ok(desafio)
                : ResponseEntity.status(HttpStatus.FORBIDDEN).build();
    }

    @PostMapping
    ResponseEntity<Void> receber(
            HttpServletRequest requisicao,
            @RequestHeader(name = "X-Hub-Signature-256", required = false) String assinatura)
            throws IOException {
        byte[] corpo = requisicao.getInputStream().readNBytes(TAMANHO_MAXIMO + 1);
        if (corpo.length > TAMANHO_MAXIMO || !assinado(corpo, assinatura)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        JsonNode raiz;
        try {
            raiz = json.readTree(corpo);
        } catch (JacksonException e) {
            return ResponseEntity.badRequest().build();
        }
        for (JsonNode entrada : raiz.path("entry")) {
            for (JsonNode mudanca : entrada.path("changes")) {
                JsonNode valor = mudanca.path("value");
                valor.path("statuses").forEach(this::situacao);
                valor.path("messages").forEach(this::mensagem);
            }
        }
        return ResponseEntity.ok().build();
    }

    private void situacao(JsonNode s) {
        SituacaoDoEnvio nova = switch (s.path("status").asString("")) {
            case "delivered" -> SituacaoDoEnvio.ENTREGUE;
            case "read" -> SituacaoDoEnvio.LIDO;
            case "failed" -> SituacaoDoEnvio.FALHOU;
            default -> null;
        };
        String id = s.path("id").asString("");
        if (nova == null || id.isBlank()) {
            return;
        }
        String motivo = nova == SituacaoDoEnvio.FALHOU
                ? "META_" + s.path("errors").path(0).path("code").asInt(0)
                : null;
        retornos.situacao(id, nova, motivo);
    }

    private void mensagem(JsonNode m) {
        // Texto digitado ou botão de resposta rápida do modelo.
        String texto = m.path("text")
                .path("body")
                .asString(m.path("button").path("text").asString(""));
        if (!RetornosDoWhatsapp.pedeParaSair(texto)) {
            return;
        }
        telefone(m.path("from").asString(""))
                .ifPresentOrElse(retornos::sair, () -> LOG.warn("Pedido de saída do WhatsApp sem número válido"));
    }

    private static Optional<Telefone> telefone(String numero) {
        try {
            return Optional.of(new Telefone(numero));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private boolean assinado(byte[] corpo, String assinatura) {
        if (!propriedades.completas() || assinatura == null || !assinatura.startsWith(PREFIXO)) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(propriedades.segredoDoApp().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return iguais(HexFormat.of().formatHex(mac.doFinal(corpo)), assinatura.substring(PREFIXO.length()));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Em tempo constante. */
    private static boolean iguais(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }
}
