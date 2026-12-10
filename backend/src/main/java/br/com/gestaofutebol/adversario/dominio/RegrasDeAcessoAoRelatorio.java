package br.com.gestaofutebol.adversario.dominio;

import java.util.Optional;
import java.util.UUID;

/** Regra de quem lê o relatório, por clube (T028). */
public interface RegrasDeAcessoAoRelatorio {

    /** Vazio: o clube nunca salvou, vale {@link AcessoAoRelatorio#PADRAO}. */
    Optional<AcessoAoRelatorio> doClube(UUID clubeId);

    void salvar(UUID clubeId, AcessoAoRelatorio acesso, UUID atualizadoPor);
}
