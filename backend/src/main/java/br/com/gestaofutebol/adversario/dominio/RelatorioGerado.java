package br.com.gestaofutebol.adversario.dominio;

import java.time.Instant;
import java.util.UUID;

/**
 * Uma versão publicada do relatório.
 *
 * @param geradoPor usuário que pediu; nulo quando gerado pelo sistema
 */
public record RelatorioGerado(UUID id, int versao, Instant geradoEm, UUID geradoPor, RelatorioDoAdversario relatorio) {}
