package br.com.gestaofutebol.identidade.adaptadores.web;

import java.util.List;

/** Códigos de recuperação e a sessão nova: as anteriores foram encerradas. */
public record DuasEtapasAtivadasResposta(List<String> codigos, TokenResposta sessao) {

    @Override
    public String toString() {
        return "DuasEtapasAtivadasResposta[***]";
    }
}
