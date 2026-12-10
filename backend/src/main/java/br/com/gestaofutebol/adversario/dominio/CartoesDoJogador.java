package br.com.gestaofutebol.adversario.dominio;

/**
 * Cartões do jogador do adversário na competição, pelas mesmas regras do elenco do clube (T007).
 *
 * @param amarelosAcumulados amarelos que contam para a próxima suspensão
 * @param jogosDeSuspensao jogos que ainda tem a cumprir
 */
public record CartoesDoJogador(int amarelosAcumulados, int jogosDeSuspensao, boolean pendurado) {}
