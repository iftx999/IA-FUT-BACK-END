package br.com.gestaofutebol.carga.adaptadores.web;

import br.com.gestaofutebol.carga.aplicacao.PainelDeCargaServico.DetalheDoAtleta;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record CargaDoAtletaResposta(
        LocalDate de,
        LocalDate ate,
        ResumoDeCargaResposta resumo,
        List<CargaTreinoResposta> sessoes,
        List<JogoDoAtletaResposta> jogos) {

    public record JogoDoAtletaResposta(
            UUID partidaId, LocalDate data, String adversario, int minutos, boolean titular, boolean expulso) {}

    static CargaDoAtletaResposta de(DetalheDoAtleta d) {
        return new CargaDoAtletaResposta(
                d.de(),
                d.ate(),
                ResumoDeCargaResposta.de(d.resumo()),
                d.sessoes().stream().map(CargaTreinoResposta::de).toList(),
                d.jogos().stream()
                        .map(j -> new JogoDoAtletaResposta(
                                j.partidaId(), j.data(), j.adversario(), j.minutos(), j.titular(), j.expulso()))
                        .toList());
    }
}
