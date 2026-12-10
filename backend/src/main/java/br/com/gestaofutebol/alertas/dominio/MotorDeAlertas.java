package br.com.gestaofutebol.alertas.dominio;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Regras de alerta, sem framework: dado um fato, a regra do clube, os usuários ativos e as
 * preferências de cada um, decide quem recebe, por qual canal e quando o e-mail pode sair.
 */
public final class MotorDeAlertas {

    private final ZoneId fuso;

    public MotorDeAlertas(ZoneId fuso) {
        this.fuso = fuso;
    }

    /**
     * @param jaNotificados usuários que já receberam este fato (deduplicação)
     * @param emailDisponivel falso quando o canal de e-mail está desligado no ambiente
     * @param comWhatsapp usuários que podem receber este fato por WhatsApp (consentimento ativo); a escolha
     *     do tipo de alerta é conferida aqui
     */
    public List<Notificacao> gerar(
            Fato fato,
            RegraAlerta regra,
            List<Destinatario> usuarios,
            Map<UUID, PreferenciasDoUsuario> preferencias,
            Set<UUID> jaNotificados,
            boolean emailDisponivel,
            Set<UUID> comWhatsapp,
            Instant agora) {
        if (!regra.ativa() || regra.tipo() != fato.tipo()) {
            return List.of();
        }
        List<Notificacao> geradas = new ArrayList<>();
        for (Destinatario d : usuarios) {
            if (!regra.destinatarios().contains(d.perfil()) || jaNotificados.contains(d.usuarioId())) {
                continue;
            }
            PreferenciasDoUsuario prefs =
                    preferencias.getOrDefault(d.usuarioId(), PreferenciasDoUsuario.padrao(d.usuarioId()));
            PreferenciasDoUsuario.Canais canais = prefs.canais(fato.tipo());
            boolean email = canais.email() && emailDisponivel;
            boolean whatsapp = canais.whatsapp() && comWhatsapp.contains(d.usuarioId());
            if (!canais.painel() && !email && !whatsapp) {
                continue;
            }
            Instant enviarEm = email ? quandoEnviar(regra.prioridade(), prefs, agora) : null;
            geradas.add(new Notificacao(
                    UUID.randomUUID(),
                    fato.clubeId(),
                    d.usuarioId(),
                    fato.tipo(),
                    regra.prioridade(),
                    fato.atletaId(),
                    fato.chave(),
                    fato.titulo(),
                    fato.mensagem(),
                    fato.link(),
                    canais.painel(),
                    agora,
                    null,
                    enviarEm,
                    null));
        }
        return geradas;
    }

    /** Quando o alerta pode sair do painel (e-mail ou WhatsApp), pelo horário silencioso. */
    public Instant quandoEnviar(Prioridade prioridade, PreferenciasDoUsuario prefs, Instant agora) {
        if (prioridade.ignoraSilencio() || prefs.silencio().isEmpty()) {
            return agora;
        }
        ZonedDateTime local = agora.atZone(fuso);
        return prefs.silencio().get().liberacao(local).toInstant();
    }
}
