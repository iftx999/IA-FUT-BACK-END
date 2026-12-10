package br.com.gestaofutebol.adversario.dominio;

/**
 * Jogador do adversário citado pelas fontes, só com o que elas entregam.
 *
 * @param nome como a fonte mais recente escreveu
 */
public record JogadorDoAdversario(
        String nome,
        Metrica<StatusDoJogador> status,
        Metrica<Integer> minutos,
        Metrica<Integer> participacoesEmGol,
        Metrica<Integer> cartoes,
        Metrica<String> formaRecente) {}
