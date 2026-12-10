package br.com.gestaofutebol.calendario.dominio;

import java.util.Objects;

/** Faixa de posições da tabela com nome e cor (ex.: 1 a 4, "Libertadores"). */
public record ZonaDaTabela(int inicio, int fim, String nome, CorDaZona cor) {

    public static final int TAMANHO_MAXIMO_NOME = 40;
    public static final int POSICAO_MAXIMA = 100;

    public ZonaDaTabela {
        Objects.requireNonNull(cor, "cor");
        nome = Objects.requireNonNullElse(nome, "").strip();
        if (nome.isEmpty() || nome.length() > TAMANHO_MAXIMO_NOME) {
            throw new IllegalArgumentException("nome da zona é obrigatório (até 40 caracteres)");
        }
        if (inicio < 1 || fim < inicio || fim > POSICAO_MAXIMA) {
            throw new IllegalArgumentException("zona " + nome + ": posições de 1 a 100, com início até o fim");
        }
    }

    public boolean contem(int posicao) {
        return posicao >= inicio && posicao <= fim;
    }

    boolean sobrepoe(ZonaDaTabela outra) {
        return inicio <= outra.fim && outra.inicio <= fim;
    }
}
