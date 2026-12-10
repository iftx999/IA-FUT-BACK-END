package br.com.gestaofutebol.carga.aplicacao;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param duracaoPadraoMin duração de uma partida sem duração registrada (2 × 45 min)
 * @param maximoDeSubstituicoes limite de substituições por partida (regra IFAB vigente: 5)
 * @param periodoMaximoDias maior período aceito nas consultas de carga
 */
@ConfigurationProperties("gf.carga")
public record PropriedadesDaCarga(int duracaoPadraoMin, int maximoDeSubstituicoes, int periodoMaximoDias) {}
