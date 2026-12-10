package br.com.gestaofutebol.fadiga.dominio;

import java.util.Optional;
import java.util.UUID;

/** Regras de fadiga salvas pelo clube. Vazio = o clube ainda usa a sugestão do sistema. */
public interface ConfiguracoesDeFadiga {

    Optional<ConfiguracaoDeFadiga> doClube(UUID clubeId);

    void salvar(UUID clubeId, ConfiguracaoDeFadiga configuracao);
}
