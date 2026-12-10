package br.com.gestaofutebol.ingestao.dominio;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Registro de uma coleta. O conteúdo fica no banco; aqui só os metadados. {@code reexecucaoDe}: a
 * coleta original, quando esta foi pedida à mão pelo analista (T019).
 */
public record ColetaBruta(
        UUID id,
        UUID clubeId,
        UUID fonteId,
        UUID partidaId,
        Duration antecedencia,
        StatusDaColeta status,
        int tentativas,
        Instant iniciadaEm,
        Instant concluidaEm,
        String tipoDeConteudo,
        String urlDeOrigem,
        String hashDoConteudo,
        String erro,
        UUID reexecucaoDe) {

    public Optional<String> erroOpcional() {
        return Optional.ofNullable(erro);
    }
}
