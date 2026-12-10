package br.com.gestaofutebol.ingestao.dominio;

import java.util.Optional;
import java.util.UUID;

/** Porta das regras do catálogo do clube (T020). */
public interface RegrasDoCatalogo {

    /** Vazio: o clube ainda não decidiu, e vale {@link QuemAdicionaFontes#PADRAO}. */
    Optional<QuemAdicionaFontes> quemAdiciona(UUID clubeId);

    void salvar(UUID clubeId, QuemAdicionaFontes quem, UUID usuarioId);
}
