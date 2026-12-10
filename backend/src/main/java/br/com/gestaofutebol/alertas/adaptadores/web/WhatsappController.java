package br.com.gestaofutebol.alertas.adaptadores.web;

import br.com.gestaofutebol.alertas.aplicacao.WhatsappServico;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Canal WhatsApp (T031): cada um liga e desliga o seu; o gestor acompanha o uso do clube. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Alertas")
class WhatsappController {

    private final WhatsappServico whatsapp;

    WhatsappController(WhatsappServico whatsapp) {
        this.whatsapp = whatsapp;
    }

    @Operation(
            operationId = "obterWhatsapp",
            summary = "Situação do WhatsApp do usuário e o texto da autorização. O número sai mascarado.")
    @GetMapping("/notificacoes/whatsapp")
    WhatsappResposta situacao(@AuthenticationPrincipal Jwt jwt) {
        return WhatsappResposta.de(whatsapp.situacao(usuario(jwt)));
    }

    @Operation(
            operationId = "pedirWhatsapp",
            summary = "Aceita a autorização e manda um código ao número. Só vale depois de confirmar.")
    @PostMapping("/notificacoes/whatsapp")
    WhatsappResposta pedir(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PedidoDeWhatsappRequisicao corpo) {
        return WhatsappResposta.de(whatsapp.pedir(usuario(jwt), corpo.telefone(), corpo.termoVersao()));
    }

    @Operation(operationId = "confirmarWhatsapp", summary = "Confirma o número com o código recebido")
    @PostMapping("/notificacoes/whatsapp/confirmacao")
    WhatsappResposta confirmar(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CodigoDoWhatsappRequisicao corpo) {
        return WhatsappResposta.de(whatsapp.confirmar(usuario(jwt), corpo.codigo()));
    }

    @Operation(operationId = "sairDoWhatsapp", summary = "Sai do canal na hora e descarta o número")
    @DeleteMapping("/notificacoes/whatsapp")
    WhatsappResposta sair(@AuthenticationPrincipal Jwt jwt) {
        return WhatsappResposta.de(whatsapp.sair(usuario(jwt)));
    }

    @Operation(operationId = "obterUsoDoWhatsapp", summary = "Mensagens do clube hoje e o limite diário (GESTOR)")
    @GetMapping("/alertas/whatsapp/uso")
    @PreAuthorize("hasRole('GESTOR')")
    UsoDoWhatsappResposta uso() {
        return UsoDoWhatsappResposta.de(whatsapp.uso());
    }

    private static UUID usuario(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
