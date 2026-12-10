package br.com.gestaofutebol.calendario.dominio;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Diferença entre a tabela calculada e a oficial de uma fonte (T015), aberta até sumir ou mudar. */
public record DivergenciaDeTabela(
        UUID id,
        UUID clubeId,
        UUID competicaoId,
        UUID fonteId,
        String fonte,
        UUID coletaId,
        String chave,
        List<ConferenciaDaTabela.Diferenca> diferencas,
        Situacao situacao,
        Instant detectadaEm,
        Instant superadaEm) {

    public enum Situacao {
        ABERTA,
        SUPERADA
    }

    public DivergenciaDeTabela {
        diferencas = List.copyOf(diferencas);
    }
}
