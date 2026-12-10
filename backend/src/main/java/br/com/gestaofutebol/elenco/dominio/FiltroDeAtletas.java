package br.com.gestaofutebol.elenco.dominio;

import java.util.Optional;

/**
 * Filtros da lista do elenco. Campos vazios não filtram. {@code ativo} padrão: só ativos.
 *
 * @param nome trecho do nome, comparado sem acento e sem diferenciar maiúsculas
 */
public record FiltroDeAtletas(
        Optional<String> nome, Optional<Posicao> posicao, Optional<StatusAtleta> status, boolean ativo) {

    public FiltroDeAtletas {
        nome = nome.map(Atleta::normalizarParaBusca).filter(n -> !n.isEmpty());
    }
}
