package br.com.gestaofutebol.alertas.adaptadores.web;

import br.com.gestaofutebol.alertas.aplicacao.NotificacaoServico;
import br.com.gestaofutebol.alertas.aplicacao.RegraAlertaServico;
import br.com.gestaofutebol.alertas.dominio.HorarioSilencioso;
import br.com.gestaofutebol.alertas.dominio.PreferenciasDoUsuario.Canais;
import br.com.gestaofutebol.alertas.dominio.TipoAlerta;
import br.com.gestaofutebol.compartilhado.adaptadores.web.PaginaResposta;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Sino (notificações do próprio usuário), preferências e regras de alerta do clube (GESTOR). */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Alertas")
class AlertasController {

    private final NotificacaoServico notificacoes;
    private final RegraAlertaServico regras;

    AlertasController(NotificacaoServico notificacoes, RegraAlertaServico regras) {
        this.notificacoes = notificacoes;
        this.regras = regras;
    }

    @Operation(operationId = "listarNotificacoes", summary = "Notificações do painel do usuário, da mais recente")
    @GetMapping("/notificacoes")
    PaginaResposta<NotificacaoResposta> listar(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "false") boolean somenteNaoLidas,
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "20") @Min(1) @Max(PedidoPagina.TAMANHO_MAXIMO) int tamanho) {
        return PaginaResposta.de(
                notificacoes.listar(usuario(jwt), somenteNaoLidas, new PedidoPagina(pagina, tamanho)),
                NotificacaoResposta::de);
    }

    @Operation(operationId = "resumirNotificacoes", summary = "Quantas notificações o usuário ainda não leu (sino)")
    @GetMapping("/notificacoes/resumo")
    ResumoDeNotificacoesResposta resumo(@AuthenticationPrincipal Jwt jwt) {
        return new ResumoDeNotificacoesResposta(notificacoes.naoLidas(usuario(jwt)));
    }

    @Operation(operationId = "lerNotificacao", summary = "Confirma a leitura de uma notificação")
    @PostMapping("/notificacoes/{id}/leitura")
    NotificacaoResposta ler(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return NotificacaoResposta.de(notificacoes.marcarLida(usuario(jwt), id));
    }

    @Operation(operationId = "lerTodasAsNotificacoes", summary = "Confirma a leitura de todas as notificações")
    @PostMapping("/notificacoes/leitura")
    ResumoDeNotificacoesResposta lerTodas(@AuthenticationPrincipal Jwt jwt) {
        notificacoes.marcarTodasLidas(usuario(jwt));
        return new ResumoDeNotificacoesResposta(notificacoes.naoLidas(usuario(jwt)));
    }

    @Operation(
            operationId = "obterPreferenciasDeNotificacao",
            summary = "Alertas que chegam ao perfil do usuário, com os canais escolhidos e o horário silencioso")
    @GetMapping("/notificacoes/preferencias")
    PreferenciasResposta preferencias(@AuthenticationPrincipal Jwt jwt) {
        return PreferenciasResposta.de(notificacoes.preferencias(usuario(jwt)));
    }

    @Operation(
            operationId = "salvarPreferenciasDeNotificacao",
            summary =
                    "Escolhe painel, e-mail e WhatsApp por tipo de alerta e o horário silencioso (alertas não críticos)")
    @PutMapping("/notificacoes/preferencias")
    PreferenciasResposta salvarPreferencias(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PreferenciasRequisicao requisicao) {
        if ((requisicao.silencioInicio() == null) != (requisicao.silencioFim() == null)) {
            throw new IllegalArgumentException("informe início e fim do horário silencioso, ou nenhum dos dois");
        }
        Map<TipoAlerta, Canais> canais = new EnumMap<>(TipoAlerta.class);
        requisicao.tipos().forEach(t -> canais.put(t.tipo(), new Canais(t.painel(), t.email(), t.whatsapp())));
        Optional<HorarioSilencioso> silencio = Optional.ofNullable(requisicao.silencioInicio())
                .map(inicio -> new HorarioSilencioso(inicio, requisicao.silencioFim()));
        return PreferenciasResposta.de(notificacoes.salvarPreferencias(usuario(jwt), canais, silencio));
    }

    @Operation(operationId = "listarRegrasDeAlerta", summary = "Regras de alerta do clube (GESTOR)")
    @GetMapping("/alertas/regras")
    @PreAuthorize("hasRole('GESTOR')")
    PaginaResposta<RegraAlertaResposta> listarRegras(
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "20") @Min(1) @Max(PedidoPagina.TAMANHO_MAXIMO) int tamanho) {
        return PaginaResposta.de(
                Pagina.de(regras.listar(), new PedidoPagina(pagina, tamanho)), RegraAlertaResposta::de);
    }

    @Operation(
            operationId = "atualizarRegraDeAlerta",
            summary = "Muda prioridade, destinatários ou liga e desliga um tipo de alerta (GESTOR)")
    @PutMapping("/alertas/regras/{tipo}")
    @PreAuthorize("hasRole('GESTOR')")
    ResponseEntity<RegraAlertaResposta> atualizarRegra(
            @PathVariable TipoAlerta tipo, @Valid @RequestBody RegraAlertaRequisicao requisicao) {
        return ResponseEntity.ok(RegraAlertaResposta.de(
                regras.atualizar(tipo, requisicao.prioridade(), requisicao.destinatarios(), requisicao.ativa())));
    }

    private static UUID usuario(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
