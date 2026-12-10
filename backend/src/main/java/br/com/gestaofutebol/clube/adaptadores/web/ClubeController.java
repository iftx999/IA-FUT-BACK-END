package br.com.gestaofutebol.clube.adaptadores.web;

import br.com.gestaofutebol.clube.aplicacao.ClubeServico;
import br.com.gestaofutebol.clube.dominio.CorHex;
import br.com.gestaofutebol.clube.dominio.Escudo;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.io.IOException;
import java.time.Duration;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** O clube é sempre o do usuário logado: não há id na URL para forçar acesso a outro clube. */
@RestController
@RequestMapping("/api/v1/clube")
@Tag(name = "Clube")
class ClubeController {

    private final ClubeServico servico;

    ClubeController(ClubeServico servico) {
        this.servico = servico;
    }

    @Operation(operationId = "obterClube", summary = "Dados básicos do clube do usuário logado (todos os perfis)")
    @GetMapping
    ClubeResposta atual() {
        return ClubeResposta.de(servico.atual());
    }

    @Operation(operationId = "atualizarClube", summary = "Edita nome e série do clube (somente GESTOR)")
    @PutMapping
    @PreAuthorize("hasRole('GESTOR')")
    ClubeResposta atualizar(@Valid @RequestBody ClubeAtualizacao requisicao) {
        return ClubeResposta.de(servico.atualizar(requisicao.nome(), requisicao.serie()));
    }

    @Operation(
            operationId = "atualizarCoresDoClube",
            summary = "Cores do tema do clube (somente GESTOR). O app ajusta o tom se o contraste não bastar")
    @PutMapping("/cores")
    @PreAuthorize("hasRole('GESTOR')")
    ClubeResposta atualizarCores(@Valid @RequestBody CoresDoClubeRequisicao requisicao) {
        return ClubeResposta.de(servico.atualizarCores(
                CorHex.opcional(requisicao.corPrimaria()), CorHex.opcional(requisicao.corSecundaria())));
    }

    @Operation(
            operationId = "obterEscudoDoClube",
            summary = "Imagem do escudo do clube (todos os perfis); 404 sem escudo")
    @ApiResponse(
            responseCode = "200",
            description = "PNG, JPEG ou WebP",
            content = @Content(mediaType = "image/*", schema = @Schema(type = "string", format = "binary")))
    @GetMapping(value = "/escudo", produces = "image/*")
    ResponseEntity<byte[]> escudo() {
        Escudo escudo = servico.escudo().orElseThrow(() -> new RecursoNaoEncontradoException("Escudo não cadastrado."));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(escudo.tipo().mime()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(7)).cachePrivate())
                .header("X-Content-Type-Options", "nosniff")
                .body(escudo.conteudo());
    }

    @Operation(
            operationId = "enviarEscudoDoClube",
            summary = "Troca o escudo (somente GESTOR): PNG, JPEG ou WebP, até o tamanho máximo configurado")
    @PutMapping(value = "/escudo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('GESTOR')")
    ClubeResposta enviarEscudo(@RequestPart("arquivo") MultipartFile arquivo) throws IOException {
        return ClubeResposta.de(servico.enviarEscudo(arquivo.getBytes()));
    }

    @Operation(operationId = "removerEscudoDoClube", summary = "Tira o escudo (somente GESTOR)")
    @DeleteMapping("/escudo")
    @PreAuthorize("hasRole('GESTOR')")
    ClubeResposta removerEscudo() {
        return ClubeResposta.de(servico.removerEscudo());
    }
}
