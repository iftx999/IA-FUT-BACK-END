package br.com.gestaofutebol.calendario.dominio;

public enum SituacaoPartida {
    AGENDADA,
    EM_ANDAMENTO,
    ENCERRADA,
    ADIADA;

    /** Só partida em andamento ou encerrada tem placar. */
    public boolean admitePlacar() {
        return this == EM_ANDAMENTO || this == ENCERRADA;
    }
}
