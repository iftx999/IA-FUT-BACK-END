package br.com.gestaofutebol.alertas.aplicacao;

import java.util.UUID;

/** Há e-mail de alerta para sair já: o despacho roda depois do commit. */
public record EmailsAgendados(UUID clubeId) {}
