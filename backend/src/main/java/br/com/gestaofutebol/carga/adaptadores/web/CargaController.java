package br.com.gestaofutebol.carga.adaptadores.web;

import br.com.gestaofutebol.carga.aplicacao.CargaServico;
import br.com.gestaofutebol.carga.aplicacao.MinutosServico;
import br.com.gestaofutebol.carga.aplicacao.PainelDeCargaServico;
import br.com.gestaofutebol.compartilhado.adaptadores.web.PaginaResposta;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Carga de treino (preparação física) e minutos jogados por partida. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Carga")
class CargaController {

    private final CargaServico cargas;
    private final PainelDeCargaServico painel;
    private final MinutosServico minutos;

    CargaController(CargaServico cargas, PainelDeCargaServico painel, MinutosServico minutos) {
        this.cargas = cargas;
        this.painel = painel;
        this.minutos = minutos;
    }

    @Operation(
            operationId = "resumirCarga",
            summary = "Carga e jogos de cada atleta ativo no período (PREPARACAO_FISICA, GESTOR e COMISSAO_TECNICA)")
    @GetMapping("/carga/resumo")
    PaginaResposta<ResumoDeCargaResposta> resumo(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "100") @Min(1) @Max(PedidoPagina.TAMANHO_MAXIMO) int tamanho) {
        return PaginaResposta.de(
                Pagina.de(painel.resumo(de, ate), new PedidoPagina(pagina, tamanho)), ResumoDeCargaResposta::de);
    }

    @Operation(
            operationId = "obterCargaDoAtleta",
            summary = "Sessões de treino e jogos do atleta no período (PREPARACAO_FISICA e GESTOR)")
    @GetMapping("/atletas/{id}/carga")
    CargaDoAtletaResposta doAtleta(
            @PathVariable UUID id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        return CargaDoAtletaResposta.de(painel.detalhe(id, de, ate));
    }

    @Operation(
            operationId = "lancarCarga",
            summary = "Lança uma sessão de treino para um ou mais atletas (PREPARACAO_FISICA e GESTOR)")
    @PostMapping("/cargas")
    ResponseEntity<List<CargaTreinoResposta>> lancar(@Valid @RequestBody LancamentoDeCargaRequisicao requisicao) {
        var gravadas = cargas.lancar(requisicao.data(), requisicao.sessaoOuPadrao(), requisicao.paraLancamentos());
        return ResponseEntity.status(201)
                .body(gravadas.stream().map(CargaTreinoResposta::de).toList());
    }

    @Operation(
            operationId = "importarCarga",
            summary = "Importa a planilha CSV de carga: grava as linhas válidas e lista os erros (PREPARACAO_FISICA e"
                    + " GESTOR)")
    @PostMapping(value = "/cargas/importacao", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ImportacaoDeCargaResposta importar(@RequestPart("arquivo") MultipartFile arquivo) throws IOException {
        return ImportacaoDeCargaResposta.de(cargas.importar(texto(arquivo.getBytes())));
    }

    @Operation(operationId = "removerCarga", summary = "Apaga uma sessão de treino (PREPARACAO_FISICA e GESTOR)")
    @DeleteMapping("/cargas/{id}")
    ResponseEntity<Void> remover(@PathVariable UUID id) {
        cargas.remover(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(
            operationId = "obterMinutosDaPartida",
            summary = "Minutos jogados por atleta na partida (todos os perfis)")
    @GetMapping("/partidas/{id}/minutos")
    MinutosDaPartidaResposta minutos(@PathVariable UUID id) {
        return MinutosDaPartidaResposta.de(minutos.obter(id));
    }

    @Operation(
            operationId = "registrarMinutosDaPartida",
            summary = "Registra a duração e as substituições da partida (GESTOR, COMISSAO_TECNICA e"
                    + " PREPARACAO_FISICA)")
    @PutMapping("/partidas/{id}/minutos")
    MinutosDaPartidaResposta registrarMinutos(@PathVariable UUID id, @Valid @RequestBody MinutosRequisicao requisicao) {
        return MinutosDaPartidaResposta.de(minutos.registrar(id, requisicao.duracaoMin(), requisicao.paraDominio()));
    }

    /** Planilha em UTF-8 ou, se não for, no padrão do Excel em português (Windows-1252). */
    static String texto(byte[] bytes) {
        try {
            return StandardCharsets.UTF_8
                    .newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
        } catch (CharacterCodingException e) {
            return new String(bytes, Charset.forName("windows-1252"));
        }
    }
}
