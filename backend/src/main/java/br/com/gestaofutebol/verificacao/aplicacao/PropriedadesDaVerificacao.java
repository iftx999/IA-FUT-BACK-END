package br.com.gestaofutebol.verificacao.aplicacao;

import java.math.BigDecimal;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Verificação cruzada (T023). Os padrões são premissas registradas como decisão em aberto em
 * docs/03-coleta-e-verificacao.md, até o analista ajustar.
 *
 * @param janela fato sobre algo que muda (disponibilidade, escalação, tática) mais velho que isso em
 *     relação ao mais recente do assunto é substituído
 * @param pesoMinimo soma mínima dos pesos das origens independentes para CONFIRMADO_POR_VARIAS
 */
@ConfigurationProperties("gf.verificacao")
public record PropriedadesDaVerificacao(Duration janela, BigDecimal pesoMinimo) {

    public PropriedadesDaVerificacao {
        janela = janela == null ? Duration.ofDays(7) : janela;
        pesoMinimo = pesoMinimo == null ? new BigDecimal("0.80") : pesoMinimo;
    }
}
