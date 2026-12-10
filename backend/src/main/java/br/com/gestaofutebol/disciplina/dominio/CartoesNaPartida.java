package br.com.gestaofutebol.disciplina.dominio;

import java.util.List;

/**
 * Cartões de um atleta numa mesma partida. Garante a súmula possível: no máximo dois amarelos e um
 * vermelho, e nenhum cartão depois da expulsão (vermelho direto ou segundo amarelo).
 */
public record CartoesNaPartida(List<Cartao> cartoes) {

    public CartoesNaPartida {
        cartoes = List.copyOf(cartoes);
    }

    public long amarelos() {
        return cartoes.stream().filter(Cartao::amarelo).count();
    }

    public long vermelhos() {
        return cartoes.size() - amarelos();
    }

    /** Vermelho direto ou dois amarelos. */
    public boolean expulso() {
        return vermelhos() > 0 || amarelos() >= 2;
    }

    /** Lança exceção se o atleta não pode receber mais este cartão na partida. */
    public void exigirQueAceita(TipoCartao novo) {
        if (expulso()) {
            throw new IllegalArgumentException("o atleta já foi expulso nesta partida");
        }
        if (novo == TipoCartao.AMARELO && amarelos() >= 2) {
            throw new IllegalArgumentException("o atleta já tem dois amarelos nesta partida");
        }
    }
}
