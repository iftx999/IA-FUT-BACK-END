package br.com.gestaofutebol.adversario.dominio;

import java.time.Instant;
import java.util.UUID;

/**
 * Uma versão gravada do dossiê.
 *
 * @param geradoPor usuário que pediu; nulo quando gerado pelo sistema
 */
public record DossieGerado(UUID id, int versao, Instant geradoEm, UUID geradoPor, DossieDoAdversario dossie) {}
