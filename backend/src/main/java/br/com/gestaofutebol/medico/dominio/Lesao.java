package br.com.gestaofutebol.medico.dominio;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Lesão de um atleta. Dado de saúde: só o perfil MEDICO vê o tipo (ver ADR 0006). As mensagens de erro
 * desta classe nunca repetem o conteúdo clínico, porque voltam na resposta da API.
 *
 * @param previsaoRetorno data prevista de volta; nula enquanto o médico não estima
 * @param liberadaEm data da alta; preenchida só quando LIBERADA
 */
public record Lesao(
        UUID id,
        UUID clubeId,
        UUID atletaId,
        String tipo,
        LocalDate data,
        LocalDate previsaoRetorno,
        SituacaoLesao situacao,
        LocalDate liberadaEm) {

    public static final int TAMANHO_MAXIMO_TIPO = 120;

    public Lesao {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(clubeId, "clubeId");
        Objects.requireNonNull(atletaId, "atletaId");
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(situacao, "situacao");
        tipo = tipo == null ? "" : tipo.strip();
        if (tipo.isEmpty() || tipo.length() > TAMANHO_MAXIMO_TIPO) {
            throw new IllegalArgumentException("o tipo da lesão é obrigatório e tem até 120 caracteres");
        }
        if (previsaoRetorno != null && previsaoRetorno.isBefore(data)) {
            throw new IllegalArgumentException("a previsão de retorno não pode ser anterior à data da lesão");
        }
        if ((situacao == SituacaoLesao.LIBERADA) != (liberadaEm != null)) {
            throw new IllegalArgumentException("a data de liberação acompanha a situação LIBERADA");
        }
        if (liberadaEm != null && liberadaEm.isBefore(data)) {
            throw new IllegalArgumentException("a liberação não pode ser anterior à data da lesão");
        }
    }

    /** Lesão nova, sempre ATIVA. A data não pode estar no futuro. */
    public static Lesao registrar(
            UUID clubeId, UUID atletaId, String tipo, LocalDate data, LocalDate previsaoRetorno, LocalDate hoje) {
        exigirQueNaoEstaNoFuturo(data, hoje);
        return new Lesao(UUID.randomUUID(), clubeId, atletaId, tipo, data, previsaoRetorno, SituacaoLesao.ATIVA, null);
    }

    /** Corrige tipo, data e previsão. A situação muda só por {@link #mudarPara}. */
    public Lesao comDados(String novoTipo, LocalDate novaData, LocalDate novaPrevisao, LocalDate hoje) {
        exigirQueNaoEstaNoFuturo(novaData, hoje);
        return new Lesao(id, clubeId, atletaId, novoTipo, novaData, novaPrevisao, situacao, liberadaEm);
    }

    /** Transição de situação. Liberar registra a data de hoje como alta. */
    public Lesao mudarPara(SituacaoLesao nova, LocalDate hoje) {
        Objects.requireNonNull(nova, "nova");
        if (nova == situacao) {
            return this;
        }
        if (!situacao.proximas().contains(nova)) {
            throw new IllegalArgumentException("a lesão não pode passar de " + situacao + " para " + nova);
        }
        LocalDate alta = nova == SituacaoLesao.LIBERADA ? max(hoje, data) : null;
        return new Lesao(id, clubeId, atletaId, tipo, data, previsaoRetorno, nova, alta);
    }

    public boolean aberta() {
        return situacao.aberta();
    }

    private static void exigirQueNaoEstaNoFuturo(LocalDate data, LocalDate hoje) {
        if (data != null && data.isAfter(hoje)) {
            throw new IllegalArgumentException("a data da lesão não pode estar no futuro");
        }
    }

    private static LocalDate max(LocalDate a, LocalDate b) {
        return a.isAfter(b) ? a : b;
    }
}
