package br.com.gestaofutebol.alertas.aplicacao;

import java.util.UUID;

/** Há mensagem de WhatsApp para sair já: o despacho roda depois do commit. */
public record MensagensAgendadas(UUID clubeId) {}
