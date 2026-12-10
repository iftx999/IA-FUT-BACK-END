package br.com.gestaofutebol.elenco.adaptadores.web;

import br.com.gestaofutebol.elenco.aplicacao.AtletaComStatus;
import br.com.gestaofutebol.elenco.dominio.Posicao;
import br.com.gestaofutebol.elenco.dominio.StatusAtleta;
import java.time.LocalDate;
import java.util.UUID;

/** Atleta para qualquer perfil. Não tem dados de contrato nem dado clínico, por desenho. */
public record AtletaResposta(
        UUID id, String nome, Posicao posicao, LocalDate dataNascimento, StatusAtleta status, boolean ativo) {

    static AtletaResposta de(AtletaComStatus a) {
        return new AtletaResposta(
                a.atleta().id(),
                a.atleta().nome(),
                a.atleta().posicao(),
                a.atleta().dataNascimento(),
                a.status(),
                a.atleta().ativo());
    }
}
