package br.com.gestaofutebol.medico.adaptadores.web;

import br.com.gestaofutebol.compartilhado.adaptadores.web.PaginaResposta;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.medico.aplicacao.AuditoriaMedicaServico;
import br.com.gestaofutebol.medico.aplicacao.DepartamentoMedicoServico;
import br.com.gestaofutebol.medico.aplicacao.IndisponibilidadeServico;
import br.com.gestaofutebol.medico.aplicacao.LesaoDetalhada;
import br.com.gestaofutebol.medico.dominio.SituacaoLesao;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.CacheControl;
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

/**
 * Departamento médico (ADR 0006). Detalhe clínico (lesões e tratamentos) só para MEDICO, com toda
 * leitura auditada e resposta marcada como não armazenável. Para os demais perfis, só a lista de
 * indisponíveis (situação e previsão de retorno). A trilha de acesso é para MEDICO e GESTOR.
 */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Departamento médico")
class DepartamentoMedicoController {

    private static final CacheControl SEM_CACHE = CacheControl.noStore();

    private final DepartamentoMedicoServico medico;
    private final IndisponibilidadeServico indisponibilidades;
    private final AuditoriaMedicaServico auditoria;

    DepartamentoMedicoController(
            DepartamentoMedicoServico medico,
            IndisponibilidadeServico indisponibilidades,
            AuditoriaMedicaServico auditoria) {
        this.medico = medico;
        this.indisponibilidades = indisponibilidades;
        this.auditoria = auditoria;
    }

    @Operation(
            operationId = "listarIndisponibilidades",
            summary = "Atletas fora por lesão: situação e previsão de retorno, sem dado clínico. Todos os perfis.")
    @GetMapping("/indisponibilidades")
    PaginaResposta<IndisponibilidadeResposta> indisponiveis(
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "50") @Min(1) @Max(PedidoPagina.TAMANHO_MAXIMO) int tamanho) {
        return PaginaResposta.de(
                indisponibilidades.listar(new PedidoPagina(pagina, tamanho)), IndisponibilidadeResposta::de);
    }

    @Operation(
            operationId = "listarLesoes",
            summary = "Lesões do clube (MEDICO). Sem situação: as em aberto. Cada atleta listado gera auditoria.")
    @GetMapping("/lesoes")
    @PreAuthorize("hasRole('MEDICO')")
    ResponseEntity<PaginaResposta<LesaoResposta>> listar(
            @AuthenticationPrincipal Jwt jwt,
            @Parameter(description = "Filtra por situação; repetir para várias") @RequestParam(required = false)
                    List<SituacaoLesao> situacao,
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "50") @Min(1) @Max(PedidoPagina.TAMANHO_MAXIMO) int tamanho) {
        Set<SituacaoLesao> situacoes =
                situacao == null || situacao.isEmpty() ? EnumSet.noneOf(SituacaoLesao.class) : EnumSet.copyOf(situacao);
        Pagina<LesaoDetalhada> resultado = medico.listar(usuario(jwt), situacoes, new PedidoPagina(pagina, tamanho));
        return semCache(PaginaResposta.de(resultado, LesaoResposta::de));
    }

    @Operation(operationId = "listarLesoesDoAtleta", summary = "Histórico clínico do atleta (MEDICO). Auditado.")
    @GetMapping("/atletas/{atletaId}/lesoes")
    @PreAuthorize("hasRole('MEDICO')")
    ResponseEntity<List<LesaoResposta>> doAtleta(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID atletaId) {
        return semCache(medico.doAtleta(usuario(jwt), atletaId).stream()
                .map(LesaoResposta::de)
                .toList());
    }

    @Operation(operationId = "obterLesao", summary = "Detalhe da lesão com tratamentos (MEDICO). Auditado.")
    @GetMapping("/lesoes/{id}")
    @PreAuthorize("hasRole('MEDICO')")
    ResponseEntity<LesaoResposta> porId(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return semCache(LesaoResposta.de(medico.porId(usuario(jwt), id)));
    }

    @Operation(
            operationId = "registrarLesao",
            summary = "Registra lesão ATIVA (MEDICO). O status do atleta passa a LESIONADO.")
    @PostMapping("/atletas/{atletaId}/lesoes")
    @PreAuthorize("hasRole('MEDICO')")
    ResponseEntity<LesaoResposta> registrar(@PathVariable UUID atletaId, @Valid @RequestBody LesaoRequisicao req) {
        LesaoDetalhada criada = medico.registrar(atletaId, req.tipo(), req.data(), req.previsaoRetorno());
        return ResponseEntity.created(
                        URI.create("/api/v1/lesoes/" + criada.lesao().id()))
                .cacheControl(SEM_CACHE)
                .body(LesaoResposta.de(criada));
    }

    @Operation(operationId = "atualizarLesao", summary = "Corrige tipo, data e previsão de retorno (MEDICO)")
    @PutMapping("/lesoes/{id}")
    @PreAuthorize("hasRole('MEDICO')")
    ResponseEntity<LesaoResposta> atualizar(@PathVariable UUID id, @Valid @RequestBody LesaoRequisicao req) {
        return semCache(LesaoResposta.de(medico.atualizar(id, req.tipo(), req.data(), req.previsaoRetorno())));
    }

    @Operation(
            operationId = "mudarSituacaoDaLesao",
            summary = "ATIVA, EM_RETORNO ou LIBERADA (MEDICO). LIBERADA é a alta e não volta atrás.")
    @PutMapping("/lesoes/{id}/situacao")
    @PreAuthorize("hasRole('MEDICO')")
    ResponseEntity<LesaoResposta> mudarSituacao(
            @PathVariable UUID id, @Valid @RequestBody SituacaoLesaoRequisicao req) {
        return semCache(LesaoResposta.de(medico.mudarSituacao(id, req.situacao())));
    }

    @Operation(operationId = "registrarTratamento", summary = "Acrescenta tratamento à lesão (MEDICO)")
    @PostMapping("/lesoes/{id}/tratamentos")
    @PreAuthorize("hasRole('MEDICO')")
    ResponseEntity<LesaoResposta> registrarTratamento(
            @PathVariable UUID id, @Valid @RequestBody TratamentoRequisicao req) {
        LesaoDetalhada lesao =
                medico.registrarTratamento(id, req.protocolo(), req.inicio(), req.fim(), req.responsavel());
        return ResponseEntity.status(201).cacheControl(SEM_CACHE).body(LesaoResposta.de(lesao));
    }

    @Operation(operationId = "atualizarTratamento", summary = "Edita ou encerra (com fim) um tratamento (MEDICO)")
    @PutMapping("/tratamentos/{id}")
    @PreAuthorize("hasRole('MEDICO')")
    ResponseEntity<LesaoResposta> atualizarTratamento(
            @PathVariable UUID id, @Valid @RequestBody TratamentoRequisicao req) {
        return semCache(LesaoResposta.de(
                medico.atualizarTratamento(id, req.protocolo(), req.inicio(), req.fim(), req.responsavel())));
    }

    @Operation(
            operationId = "listarAcessosDadoMedico",
            summary = "Trilha de leituras do detalhe clínico, da mais recente (MEDICO e GESTOR)")
    @GetMapping("/acessos-dado-medico")
    @PreAuthorize("hasAnyRole('MEDICO', 'GESTOR')")
    PaginaResposta<AcessoDadoMedicoResposta> acessos(
            @RequestParam(required = false) UUID atletaId,
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "50") @Min(1) @Max(PedidoPagina.TAMANHO_MAXIMO) int tamanho) {
        return PaginaResposta.de(
                auditoria.listar(Optional.ofNullable(atletaId), new PedidoPagina(pagina, tamanho)),
                AcessoDadoMedicoResposta::de);
    }

    private static UUID usuario(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }

    private static <T> ResponseEntity<T> semCache(T corpo) {
        return ResponseEntity.ok().cacheControl(SEM_CACHE).body(corpo);
    }
}
