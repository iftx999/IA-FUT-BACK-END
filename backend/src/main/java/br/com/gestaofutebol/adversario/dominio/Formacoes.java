package br.com.gestaofutebol.adversario.dominio;

import java.util.List;

/**
 * Formações que as fontes atribuem ao adversário.
 *
 * @param maisUsada a mais citada; no empate, a citada mais recentemente
 * @param variacoes as outras, da mais citada para a menos
 */
public record Formacoes(FormacaoCitada maisUsada, List<FormacaoCitada> variacoes) {

    public Formacoes {
        variacoes = List.copyOf(variacoes);
    }
}
