package br.com.gestaofutebol.elenco.dominio;

import java.util.Optional;
import java.util.UUID;

public interface Contratos {

    Optional<Contrato> doAtleta(UUID clubeId, UUID atletaId);

    Contrato salvar(Contrato contrato);
}
