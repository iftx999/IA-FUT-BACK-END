package br.com.gestaofutebol.calendario.dominio;

import java.util.Optional;
import java.util.UUID;

/** Porta das regras da tabela gravadas por competição. */
public interface RegrasDeClassificacao {

    Optional<RegrasDaClassificacao> daCompeticao(UUID clubeId, UUID competicaoId);

    RegrasDaClassificacao salvar(RegrasDaClassificacao regras);
}
