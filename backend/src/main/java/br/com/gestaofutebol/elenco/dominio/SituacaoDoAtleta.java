package br.com.gestaofutebol.elenco.dominio;

import java.util.Objects;
import java.util.UUID;

/** Fatos que determinam o status de um atleta, sem dado clínico: condição disciplinar e médica. */
public record SituacaoDoAtleta(UUID atletaId, CondicaoDisciplinar disciplina, CondicaoMedica medica) {

    public SituacaoDoAtleta {
        Objects.requireNonNull(atletaId, "atletaId");
        Objects.requireNonNull(disciplina, "disciplina");
        Objects.requireNonNull(medica, "medica");
    }

    public static SituacaoDoAtleta regular(UUID atletaId) {
        return new SituacaoDoAtleta(atletaId, CondicaoDisciplinar.REGULAR, CondicaoMedica.DISPONIVEL);
    }
}
