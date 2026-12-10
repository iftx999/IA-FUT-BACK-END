package br.com.gestaofutebol.importacao.dominio;

import br.com.gestaofutebol.elenco.dominio.Posicao;
import java.util.Optional;

/**
 * Posição como a fonte informa (T036): só o setor do campo. A posição do elenco é mais detalhada e é
 * sempre escolhida pelo gestor; a única que dá para sugerir é a de goleiro, que não tem variação.
 */
public enum PosicaoGeral {
    GOLEIRO,
    DEFENSOR,
    MEIO_CAMPISTA,
    ATACANTE;

    /** Posição do elenco que a posição geral define sozinha. Defensor pode ser zagueiro ou lateral, etc. */
    public Optional<Posicao> posicaoDefinida() {
        return this == GOLEIRO ? Optional.of(Posicao.GOLEIRO) : Optional.empty();
    }
}
