package br.com.gestaofutebol.tatica.adaptadores.web;

import br.com.gestaofutebol.elenco.adaptadores.web.AtletaResumoResposta;
import br.com.gestaofutebol.tatica.aplicacao.EscalacaoDetalhada;
import br.com.gestaofutebol.tatica.dominio.Versao;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Escalação sem status nem dado clínico: o status vem da lista do elenco. */
public record EscalacaoResposta(
        UUID partidaId,
        Versao versao,

        @Schema(description = "Se é a versão usada no jogo: só ela conta nos minutos e no relatório do adversário")
        boolean principal,

        String formacao,

        @Schema(description = "Um por vaga, na ordem das vagas da formação")
        List<AtletaResumoResposta> titulares,

        @Schema(description = "Na ordem do banco") List<AtletaResumoResposta> reservas,

        @Schema(description = "Só as vagas fora do lugar da formação")
        List<PosicaoLivreDto> posicoes,

        List<SetaDto> setas,
        Instant atualizadaEm) {

    static EscalacaoResposta de(EscalacaoDetalhada d) {
        return new EscalacaoResposta(
                d.escalacao().partidaId(),
                d.escalacao().versao(),
                d.escalacao().principal(),
                d.escalacao().formacao(),
                d.titulares().stream().map(AtletaResumoResposta::de).toList(),
                d.reservas().stream().map(AtletaResumoResposta::de).toList(),
                PosicaoLivreDto.de(d.escalacao().desenho()),
                d.escalacao().desenho().setas().stream().map(SetaDto::de).toList(),
                d.escalacao().atualizadaEm());
    }
}
