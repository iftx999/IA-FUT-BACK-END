package br.com.gestaofutebol.importacao.dominio;

/**
 * O que uma equivalência liga. Competição, time e atleta são reconciliados por nome (e podem ir para a
 * fila de revisão); partida e cartão são criados pela própria importação e ligados na hora.
 */
public enum TipoDeEntidade {
    COMPETICAO(true),
    TIME(true),
    ATLETA(true),
    PARTIDA(false),
    CARTAO(false);

    private final boolean reconciliavel;

    TipoDeEntidade(boolean reconciliavel) {
        this.reconciliavel = reconciliavel;
    }

    public boolean reconciliavel() {
        return reconciliavel;
    }
}
