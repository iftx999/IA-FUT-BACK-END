package br.com.gestaofutebol.carga.adaptadores.web;

import br.com.gestaofutebol.carga.aplicacao.MinutosDaPartida;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;

public record MinutosDaPartidaResposta(
        UUID partidaId,

        @Schema(description = "Sem escalação salva não há minutos")
        boolean comEscalacao,

        @Schema(description = "A partida já começou e tem escalação: dá para registrar substituições")
        boolean podeRegistrar,

        int duracaoMin,

        @Schema(description = "Falso = duração padrão da configuração")
        boolean duracaoRegistrada,

        List<ParticipacaoNaPartidaResposta> participacoes,
        List<SubstituicaoNaPartidaResposta> substituicoes,

        @Schema(description = "Reservas da escalação, na ordem do banco")
        List<UUID> reservas,

        @Schema(
                types = {"string", "null"},
                description = "As substituições gravadas não batem com a escalação atual")
        String inconsistencia) {

    public record ParticipacaoNaPartidaResposta(
            UUID atletaId, boolean titular, int entrada, int saida, int minutos, boolean expulso) {}

    public record SubstituicaoNaPartidaResposta(int minuto, UUID saiId, UUID entraId) {}

    static MinutosDaPartidaResposta de(MinutosDaPartida m) {
        return new MinutosDaPartidaResposta(
                m.partidaId(),
                m.comEscalacao(),
                m.podeRegistrar(),
                m.duracao(),
                m.duracaoRegistrada(),
                m.participacoes().stream()
                        .map(p -> new ParticipacaoNaPartidaResposta(
                                p.atletaId(), p.titular(), p.entrada(), p.saida(), p.minutos(), p.expulso()))
                        .toList(),
                m.substituicoes().stream()
                        .map(s -> new SubstituicaoNaPartidaResposta(s.minuto(), s.saiId(), s.entraId()))
                        .toList(),
                m.reservas(),
                m.inconsistencia());
    }
}
