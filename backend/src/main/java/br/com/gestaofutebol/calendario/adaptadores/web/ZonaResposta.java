package br.com.gestaofutebol.calendario.adaptadores.web;

import br.com.gestaofutebol.calendario.dominio.CorDaZona;
import br.com.gestaofutebol.calendario.dominio.ZonaDaTabela;

public record ZonaResposta(int inicio, int fim, String nome, CorDaZona cor) {

    static ZonaResposta de(ZonaDaTabela z) {
        return new ZonaResposta(z.inicio(), z.fim(), z.nome(), z.cor());
    }
}
