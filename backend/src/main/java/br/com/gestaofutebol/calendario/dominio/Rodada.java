package br.com.gestaofutebol.calendario.dominio;

import java.util.Objects;
import java.util.UUID;

/** Rodada (pontos corridos) ou fase (mata-mata), numerada dentro da competição. */
public record Rodada(UUID id, UUID clubeId, UUID competicaoId, int numero, String descricao) {

    public static final int TAMANHO_MAXIMO_DESCRICAO = 60;

    /** {@code descricao} é opcional (ex.: "Quartas de final"). */
    public Rodada {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(clubeId, "clubeId");
        Objects.requireNonNull(competicaoId, "competicaoId");
        if (numero < 1) {
            throw new IllegalArgumentException("o número da rodada começa em 1");
        }
        descricao = descricao == null || descricao.isBlank() ? null : descricao.strip();
        if (descricao != null && descricao.length() > TAMANHO_MAXIMO_DESCRICAO) {
            throw new IllegalArgumentException("descrição da rodada com até 60 caracteres");
        }
    }

    public static Rodada nova(Competicao competicao, int numero, String descricao) {
        return new Rodada(UUID.randomUUID(), competicao.clubeId(), competicao.id(), numero, descricao);
    }

    public Rodada comDescricao(String novaDescricao) {
        return new Rodada(id, clubeId, competicaoId, numero, novaDescricao);
    }
}
