package br.com.gestaofutebol.importacao.dominio;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Liga um identificador da fonte (id externo e nome) a uma entidade do sistema. Única por fonte, tipo
 * e id externo: é o que torna a reimportação idempotente.
 *
 * @param candidatos sugestões para o analista (só em PENDENTE), da mais parecida
 * @param automatica ligada pelo sistema (nome idêntico) e não pelo analista
 */
public record Equivalencia(
        UUID id,
        UUID clubeId,
        UUID fonteId,
        TipoDeEntidade tipo,
        String idExterno,
        String nomeNaFonte,
        UUID entidadeId,
        SituacaoDaEquivalencia situacao,
        List<UUID> candidatos,
        boolean automatica,
        Instant criadaEm,
        Instant resolvidaEm,
        UUID resolvidaPor) {

    public static final int TAMANHO_MAXIMO_ID = 120;
    public static final int TAMANHO_MAXIMO_NOME = 200;

    public Equivalencia {
        Objects.requireNonNull(id);
        Objects.requireNonNull(clubeId);
        Objects.requireNonNull(fonteId);
        Objects.requireNonNull(tipo);
        Objects.requireNonNull(situacao);
        Objects.requireNonNull(criadaEm);
        if (idExterno == null || idExterno.isBlank() || idExterno.length() > TAMANHO_MAXIMO_ID) {
            throw new IllegalArgumentException("id externo inválido");
        }
        if (nomeNaFonte != null && nomeNaFonte.length() > TAMANHO_MAXIMO_NOME) {
            nomeNaFonte = nomeNaFonte.substring(0, TAMANHO_MAXIMO_NOME);
        }
        if (situacao == SituacaoDaEquivalencia.LIGADA && entidadeId == null) {
            throw new IllegalArgumentException("equivalência ligada precisa da entidade");
        }
        candidatos = candidatos == null ? List.of() : List.copyOf(candidatos);
    }

    public static Equivalencia ligadaAutomaticamente(
            UUID clubeId,
            UUID fonteId,
            TipoDeEntidade tipo,
            String idExterno,
            String nome,
            UUID entidadeId,
            Instant agora) {
        return new Equivalencia(
                UUID.randomUUID(),
                clubeId,
                fonteId,
                tipo,
                idExterno,
                nome,
                entidadeId,
                SituacaoDaEquivalencia.LIGADA,
                List.of(),
                true,
                agora,
                agora,
                null);
    }

    public static Equivalencia pendente(
            UUID clubeId,
            UUID fonteId,
            TipoDeEntidade tipo,
            String idExterno,
            String nome,
            List<UUID> candidatos,
            Instant agora) {
        if (!tipo.reconciliavel()) {
            throw new IllegalArgumentException(tipo + " não vai para revisão");
        }
        return new Equivalencia(
                UUID.randomUUID(),
                clubeId,
                fonteId,
                tipo,
                idExterno,
                nome,
                null,
                SituacaoDaEquivalencia.PENDENTE,
                candidatos,
                false,
                agora,
                null,
                null);
    }

    /** Ainda pendente: atualiza nome e sugestões com o que a fonte mandou agora. */
    public Equivalencia comSugestoes(String nome, List<UUID> novos) {
        return new Equivalencia(
                id,
                clubeId,
                fonteId,
                tipo,
                idExterno,
                nome,
                entidadeId,
                situacao,
                novos,
                automatica,
                criadaEm,
                resolvidaEm,
                resolvidaPor);
    }

    public Equivalencia ligar(UUID entidade, UUID usuario, Instant agora) {
        Objects.requireNonNull(entidade);
        return new Equivalencia(
                id,
                clubeId,
                fonteId,
                tipo,
                idExterno,
                nomeNaFonte,
                entidade,
                SituacaoDaEquivalencia.LIGADA,
                List.of(),
                false,
                criadaEm,
                agora,
                usuario);
    }

    public Equivalencia ignorar(UUID usuario, Instant agora) {
        return new Equivalencia(
                id,
                clubeId,
                fonteId,
                tipo,
                idExterno,
                nomeNaFonte,
                null,
                SituacaoDaEquivalencia.IGNORADA,
                List.of(),
                false,
                criadaEm,
                agora,
                usuario);
    }

    public boolean ligada() {
        return situacao == SituacaoDaEquivalencia.LIGADA;
    }
}
