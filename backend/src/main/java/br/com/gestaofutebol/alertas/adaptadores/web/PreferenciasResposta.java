package br.com.gestaofutebol.alertas.adaptadores.web;

import br.com.gestaofutebol.alertas.aplicacao.NotificacaoServico;
import br.com.gestaofutebol.alertas.dominio.HorarioSilencioso;
import br.com.gestaofutebol.alertas.dominio.Prioridade;
import br.com.gestaofutebol.alertas.dominio.TipoAlerta;
import br.com.gestaofutebol.alertas.dominio.whatsapp.ModeloDeMensagem;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalTime;
import java.util.List;

public record PreferenciasResposta(
        @Schema(description = "Só os tipos que chegam ao perfil do usuário")
        List<PreferenciaDeTipoResposta> tipos,

        @Schema(
                types = {"string", "null"},
                format = "time",
                description = "Nulo sem horário silencioso")
        LocalTime silencioInicio,

        @Schema(
                types = {"string", "null"},
                format = "time")
        LocalTime silencioFim,

        @Schema(description = "Falso quando o ambiente não tem servidor de e-mail")
        boolean emailDisponivel) {

    public record PreferenciaDeTipoResposta(
            TipoAlerta tipo,
            String rotulo,
            Prioridade prioridade,
            boolean painel,
            boolean email,

            @Schema(description = "Só sai com o WhatsApp do usuário ligado")
            boolean whatsapp,

            @Schema(description = "Falso no alerta que não existe no WhatsApp")
            boolean temWhatsapp) {}

    static PreferenciasResposta de(NotificacaoServico.Preferencias p) {
        return new PreferenciasResposta(
                p.tipos().stream()
                        .map(t -> new PreferenciaDeTipoResposta(
                                t.regra().tipo(),
                                t.regra().tipo().rotulo(),
                                t.regra().prioridade(),
                                t.canais().painel(),
                                t.canais().email(),
                                t.canais().whatsapp(),
                                ModeloDeMensagem.de(t.regra().tipo()).isPresent()))
                        .toList(),
                p.silencio().map(HorarioSilencioso::inicio).orElse(null),
                p.silencio().map(HorarioSilencioso::fim).orElse(null),
                p.emailDisponivel());
    }
}
