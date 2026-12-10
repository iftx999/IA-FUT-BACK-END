package br.com.gestaofutebol.tatica.adaptadores.web;

import br.com.gestaofutebol.tatica.dominio.Formacao;
import java.util.List;

public record FormacaoResposta(String codigo, String nome, List<VagaResposta> vagas) {

    static FormacaoResposta de(Formacao f) {
        return new FormacaoResposta(
                f.codigo(), f.nome(), f.vagas().stream().map(VagaResposta::de).toList());
    }
}
