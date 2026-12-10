package br.com.gestaofutebol.disciplina.dominio;

/**
 * Situação de um atleta numa competição.
 *
 * @param amarelosAcumulados amarelos que contam para a próxima suspensão
 * @param jogosDeSuspensao jogos de suspensão ainda não cumpridos
 */
public record SituacaoDisciplinar(int amarelosAcumulados, int jogosDeSuspensao, EstadoDisciplinar estado) {

    public static final SituacaoDisciplinar REGULAR = new SituacaoDisciplinar(0, 0, EstadoDisciplinar.REGULAR);
}
