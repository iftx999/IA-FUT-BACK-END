package br.com.gestaofutebol.medico.aplicacao;

import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.medico.dominio.Lesao;
import br.com.gestaofutebol.medico.dominio.Tratamento;
import java.util.List;

/** Lesão com o atleta e os tratamentos. Dado clínico: só sai pelos endpoints do perfil MEDICO. */
public record LesaoDetalhada(Lesao lesao, Atleta atleta, List<Tratamento> tratamentos) {

    public LesaoDetalhada {
        tratamentos = List.copyOf(tratamentos);
    }
}
