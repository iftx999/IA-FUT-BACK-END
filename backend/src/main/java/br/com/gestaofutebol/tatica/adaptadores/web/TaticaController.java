package br.com.gestaofutebol.tatica.adaptadores.web;

import br.com.gestaofutebol.compartilhado.adaptadores.web.PaginaResposta;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.tatica.aplicacao.EscalacaoServico;
import br.com.gestaofutebol.tatica.dominio.Versao;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Tática: formações (configuração) e escalação por partida. Edição para GESTOR e COMISSAO_TECNICA. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Tática")
class TaticaController {

    private final EscalacaoServico servico;

    TaticaController(EscalacaoServico servico) {
        this.servico = servico;
    }

    @Operation(operationId = "listarFormacoes", summary = "Formações configuradas, com as 11 vagas de cada uma")
    @GetMapping("/formacoes")
    PaginaResposta<FormacaoResposta> formacoes(
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "50") @Min(1) @Max(PedidoPagina.TAMANHO_MAXIMO) int tamanho) {
        return PaginaResposta.de(
                Pagina.de(servico.formacoes(), new PedidoPagina(pagina, tamanho)), FormacaoResposta::de);
    }

    @Operation(
            operationId = "obterEscalacao",
            summary = "Versões salvas da escalação da partida e a da partida anterior do clube, para comparar")
    @GetMapping("/partidas/{partidaId}/escalacao")
    EscalacaoDaPartidaResposta obter(@PathVariable UUID partidaId) {
        return EscalacaoDaPartidaResposta.de(servico.daPartida(partidaId), servico.limites());
    }

    @Operation(
            operationId = "salvarEscalacao",
            summary =
                    "Grava uma versão da escalação da partida (GESTOR ou COMISSAO_TECNICA): 11 titulares, sem repetição,"
                            + " só atletas ativos do clube")
    @PutMapping("/partidas/{partidaId}/escalacao")
    @PreAuthorize("hasAnyRole('GESTOR', 'COMISSAO_TECNICA')")
    EscalacaoResposta salvar(
            @PathVariable UUID partidaId,
            @RequestParam(defaultValue = "A") Versao versao,
            @Valid @RequestBody EscalacaoRequisicao requisicao) {
        return EscalacaoResposta.de(servico.salvar(
                partidaId,
                versao,
                requisicao.formacao(),
                requisicao.titulares(),
                requisicao.reservas(),
                requisicao.desenho()));
    }

    @Operation(
            operationId = "usarVersaoNoJogo",
            summary = "Escolhe a versão usada no jogo (GESTOR ou COMISSAO_TECNICA): só ela conta nos minutos jogados"
                    + " e no relatório do adversário")
    @PutMapping("/partidas/{partidaId}/escalacao/versao-do-jogo")
    @PreAuthorize("hasAnyRole('GESTOR', 'COMISSAO_TECNICA')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void usarNoJogo(@PathVariable UUID partidaId, @RequestParam Versao versao) {
        servico.usarNoJogo(partidaId, versao);
    }
}
