package br.com.gestaofutebol.medico.dominio;

import java.util.EnumSet;
import java.util.Set;

/**
 * Situação da lesão. ATIVA: fora de treino e jogo. EM_RETORNO: em transição, ainda sem alta. LIBERADA:
 * alta médica; é final (uma recaída depois da alta é uma lesão nova, para o histórico ficar fiel).
 */
public enum SituacaoLesao {
    ATIVA,
    EM_RETORNO,
    LIBERADA;

    /** Transições permitidas a partir desta situação. EM_RETORNO volta para ATIVA em caso de piora. */
    public Set<SituacaoLesao> proximas() {
        return switch (this) {
            case ATIVA -> EnumSet.of(EM_RETORNO, LIBERADA);
            case EM_RETORNO -> EnumSet.of(ATIVA, LIBERADA);
            case LIBERADA -> EnumSet.noneOf(SituacaoLesao.class);
        };
    }

    public boolean aberta() {
        return this != LIBERADA;
    }
}
