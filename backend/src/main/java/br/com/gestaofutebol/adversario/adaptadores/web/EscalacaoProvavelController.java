package br.com.gestaofutebol.adversario.adaptadores.web;

import br.com.gestaofutebol.adversario.aplicacao.EscalacaoProvavelServico;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Adversário")
class EscalacaoProvavelController {

    private final EscalacaoProvavelServico servico;

    EscalacaoProvavelController(EscalacaoProvavelServico servico) {
        this.servico = servico;
    }

    @Operation(
            operationId = "obterEscalacaoProvavelDoAdversario",
            summary = "Escalação provável do adversário da partida, calculada na hora, com o selo e a fonte de"
                    + " cada jogador (quem lê o relatório do adversário)")
    @GetMapping("/partidas/{partidaId}/escalacao-provavel")
    EscalacaoProvavelResposta obter(@PathVariable UUID partidaId) {
        return EscalacaoProvavelResposta.de(servico.daPartida(partidaId));
    }
}
