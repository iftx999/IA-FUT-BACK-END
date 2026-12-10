package br.com.gestaofutebol.carga.dominio;

import java.util.List;
import java.util.UUID;

public interface ElencoParaCarga {

    /** Atletas ativos, por nome. */
    List<AtletaDoElenco> ativos(UUID clubeId);
}
