package br.com.gestaofutebol.identidade.adaptadores.web;

import br.com.gestaofutebol.identidade.aplicacao.SenhaServico.DadosDoLink;
import br.com.gestaofutebol.identidade.dominio.TipoDeTokenDeSenha;

public record LinkDeSenhaResposta(TipoDeTokenDeSenha tipo, String nome, String email, String clube) {

    static LinkDeSenhaResposta de(DadosDoLink dados) {
        return new LinkDeSenhaResposta(dados.tipo(), dados.nome(), dados.email(), dados.clube());
    }
}
