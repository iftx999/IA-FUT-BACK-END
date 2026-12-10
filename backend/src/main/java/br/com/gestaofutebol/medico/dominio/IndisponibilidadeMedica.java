package br.com.gestaofutebol.medico.dominio;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * O que os demais perfis podem saber de um atleta com lesão em aberto: a situação e a previsão de
 * retorno em nível de data. Nunca o tipo da lesão nem o tratamento.
 *
 * @param previsaoRetorno a mais tardia das lesões em aberto; nula se alguma ainda não tem previsão
 */
public record IndisponibilidadeMedica(UUID atletaId, SituacaoLesao situacao, LocalDate previsaoRetorno) {

    public IndisponibilidadeMedica {
        Objects.requireNonNull(atletaId, "atletaId");
        Objects.requireNonNull(situacao, "situacao");
        if (!situacao.aberta()) {
            throw new IllegalArgumentException("só lesão em aberto gera indisponibilidade");
        }
    }

    /**
     * Resume as lesões em aberto de um atleta: ATIVA prevalece sobre EM_RETORNO. Vazio se não há
     * lesão em aberto.
     */
    public static Optional<IndisponibilidadeMedica> de(UUID atletaId, List<Lesao> lesoesDoAtleta) {
        List<Lesao> abertas = lesoesDoAtleta.stream().filter(Lesao::aberta).toList();
        if (abertas.isEmpty()) {
            return Optional.empty();
        }
        SituacaoLesao situacao = abertas.stream().anyMatch(l -> l.situacao() == SituacaoLesao.ATIVA)
                ? SituacaoLesao.ATIVA
                : SituacaoLesao.EM_RETORNO;
        LocalDate previsao = abertas.stream().anyMatch(l -> l.previsaoRetorno() == null)
                ? null
                : abertas.stream()
                        .map(Lesao::previsaoRetorno)
                        .max(Comparator.naturalOrder())
                        .orElse(null);
        return Optional.of(new IndisponibilidadeMedica(atletaId, situacao, previsao));
    }
}
