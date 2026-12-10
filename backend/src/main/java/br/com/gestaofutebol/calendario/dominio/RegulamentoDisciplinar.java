package br.com.gestaofutebol.calendario.dominio;

/**
 * Regras de cartão de uma competição. O regulamento muda por competição e temporada, por isso nada
 * disso fica fixo no código das regras (ver docs/08-regras-disciplinares.md).
 *
 * @param amarelosParaSuspensao amarelos acumulados que geram suspensão de um jogo
 * @param jogosPorVermelho jogos de suspensão por expulsão (vermelho direto ou dois amarelos na partida)
 * @param zerarAmarelosNaRodada rodada a partir da qual a contagem de amarelos recomeça; nulo se não houver
 */
public record RegulamentoDisciplinar(int amarelosParaSuspensao, int jogosPorVermelho, Integer zerarAmarelosNaRodada) {

    /** Padrão de uma competição nova, confirmado pelo produto em 2026-12-07. */
    public static final RegulamentoDisciplinar PADRAO = new RegulamentoDisciplinar(3, 1, null);

    public static final int MAXIMO = 20;

    public RegulamentoDisciplinar {
        if (amarelosParaSuspensao < 1 || amarelosParaSuspensao > MAXIMO) {
            throw new IllegalArgumentException("amarelos para suspensão deve estar entre 1 e " + MAXIMO);
        }
        if (jogosPorVermelho < 0 || jogosPorVermelho > MAXIMO) {
            throw new IllegalArgumentException("jogos por vermelho deve estar entre 0 e " + MAXIMO);
        }
        if (zerarAmarelosNaRodada != null && zerarAmarelosNaRodada < 1) {
            throw new IllegalArgumentException("rodada para zerar amarelos deve ser 1 ou mais");
        }
    }
}
