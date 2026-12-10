package br.com.gestaofutebol.verificacao.adaptadores.web;

import br.com.gestaofutebol.ingestao.dominio.TipoDeFonte;
import br.com.gestaofutebol.verificacao.dominio.FatoVerificado;
import br.com.gestaofutebol.verificacao.dominio.NivelDeConfianca;
import br.com.gestaofutebol.verificacao.dominio.TipoDeFato;
import java.time.Instant;
import java.util.UUID;

/** Selo de origem de um item do sistema (partida, cartão) que veio de fonte externa. Sem URL. */
public record OrigemDeDadoResposta(
        UUID entidadeId,
        TipoDeFato tipo,
        NivelDeConfianca confianca,
        String fonte,
        TipoDeFonte tipoDeFonte,
        Instant coletadoEm) {

    static OrigemDeDadoResposta de(FatoVerificado f) {
        return new OrigemDeDadoResposta(
                f.entidadeId(),
                f.tipo(),
                f.confianca(),
                f.origem().fonte(),
                f.origem().tipoDaFonte(),
                f.origem().coletadoEm());
    }
}
