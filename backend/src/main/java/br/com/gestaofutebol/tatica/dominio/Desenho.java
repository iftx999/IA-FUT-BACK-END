package br.com.gestaofutebol.tatica.dominio;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * O que a comissão desenhou por cima da formação: {@code posicoes} livres, pela vaga (0 a 10), e as
 * {@code setas}. Vaga sem posição livre fica no lugar dela na formação.
 */
public record Desenho(Map<Integer, Ponto> posicoes, List<Seta> setas) {

    public static final Desenho VAZIO = new Desenho(Map.of(), List.of());

    public Desenho {
        posicoes = java.util.Collections.unmodifiableMap(new TreeMap<>(posicoes));
        setas = List.copyOf(setas);
        if (posicoes.keySet().stream().anyMatch(v -> v < 0 || v >= Formacao.TITULARES)) {
            throw new IllegalArgumentException("posição livre de uma vaga que não existe");
        }
    }
}
