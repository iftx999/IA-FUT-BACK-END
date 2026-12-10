package br.com.gestaofutebol.compartilhado.aplicacao;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Caixa de saída de eventos (ADR 0010).
 *
 * @param intervalo de quanto em quanto tempo o agendador procura eventos não publicados
 * @param republicarApos evento gravado há mais que isso e ainda não confirmado é publicado de novo
 * @param confirmacaoDoBroker espera máxima pela confirmação do broker
 */
@ConfigurationProperties("gf.eventos")
public record PropriedadesDosEventos(Duration intervalo, Duration republicarApos, Duration confirmacaoDoBroker) {}
