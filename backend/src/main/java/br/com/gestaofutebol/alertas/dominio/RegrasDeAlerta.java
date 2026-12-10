package br.com.gestaofutebol.alertas.dominio;

import java.util.Optional;
import java.util.UUID;

public interface RegrasDeAlerta {

    /** Regra gravada pelo clube, se houver (sem ela vale {@link RegraAlerta#padrao}). */
    Optional<RegraAlerta> gravada(UUID clubeId, TipoAlerta tipo);

    default RegraAlerta vigente(UUID clubeId, TipoAlerta tipo) {
        return gravada(clubeId, tipo).orElseGet(() -> RegraAlerta.padrao(clubeId, tipo));
    }

    RegraAlerta salvar(RegraAlerta regra);
}
