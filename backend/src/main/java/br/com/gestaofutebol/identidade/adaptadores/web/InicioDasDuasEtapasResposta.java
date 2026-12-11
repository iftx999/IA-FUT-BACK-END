package br.com.gestaofutebol.identidade.adaptadores.web;

import br.com.gestaofutebol.identidade.aplicacao.SegundoFatorServico.Inicio;

/** Mostrado uma vez, para o aplicativo autenticador. */
public record InicioDasDuasEtapasResposta(String segredo, String endereco) {

    static InicioDasDuasEtapasResposta de(Inicio inicio) {
        return new InicioDasDuasEtapasResposta(inicio.segredo(), inicio.endereco());
    }

    @Override
    public String toString() {
        return "InicioDasDuasEtapasResposta[***]";
    }
}
