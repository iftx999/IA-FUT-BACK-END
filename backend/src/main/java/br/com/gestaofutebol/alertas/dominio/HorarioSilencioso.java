package br.com.gestaofutebol.alertas.dominio;

import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.Objects;

/**
 * Janela em que alertas não críticos não saem por e-mail (ficam para o fim da janela). Pode cruzar
 * a meia-noite (ex.: 22h às 7h). No painel o alerta aparece na hora: é ali que o usuário olha.
 */
public record HorarioSilencioso(LocalTime inicio, LocalTime fim) {

    public HorarioSilencioso {
        Objects.requireNonNull(inicio);
        Objects.requireNonNull(fim);
        if (inicio.equals(fim)) {
            throw new IllegalArgumentException("início e fim do horário silencioso devem ser diferentes");
        }
    }

    public boolean contem(LocalTime hora) {
        return inicio.isBefore(fim)
                ? !hora.isBefore(inicio) && hora.isBefore(fim)
                : !hora.isBefore(inicio) || hora.isBefore(fim);
    }

    /** Fim da janela em que {@code agora} está (hoje ou amanhã), ou o próprio {@code agora} se fora dela. */
    public ZonedDateTime liberacao(ZonedDateTime agora) {
        if (!contem(agora.toLocalTime())) {
            return agora;
        }
        ZonedDateTime fimHoje = agora.with(fim).withSecond(0).withNano(0);
        return fimHoje.isAfter(agora) ? fimHoje : fimHoje.plusDays(1);
    }
}
