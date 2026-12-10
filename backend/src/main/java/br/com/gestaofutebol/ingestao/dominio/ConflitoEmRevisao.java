package br.com.gestaofutebol.ingestao.dominio;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Conflito de fontes guardado para o analista decidir qual valor vale (T019). */
public record ConflitoEmRevisao(
        UUID id,
        UUID partidaId,
        String partida,
        String dado,
        List<ConflitoDeFontes.Valor> valores,
        Situacao situacao,
        Instant ocorridoEm,
        String valorEscolhido,
        Instant resolvidoEm) {

    public enum Situacao {
        PENDENTE,
        RESOLVIDO
    }
}
