package br.com.gestaofutebol.importacao.aplicacao;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Fontes criadas ao montar o clube a partir da fonte (T035). Premissas até o clube decidir.
 *
 * @param antecedenciasMin horários de coleta, em minutos antes do jogo (negativo é depois do início)
 * @param pesoDeConfianca peso das fontes criadas (0 a 1)
 */
@ConfigurationProperties("gf.clube-pela-fonte")
public record PropriedadesDoClubePelaFonte(List<Integer> antecedenciasMin, BigDecimal pesoDeConfianca) {

    public PropriedadesDoClubePelaFonte {
        antecedenciasMin =
                antecedenciasMin == null || antecedenciasMin.isEmpty() ? List.of(-180) : List.copyOf(antecedenciasMin);
        pesoDeConfianca = pesoDeConfianca == null ? new BigDecimal("0.9") : pesoDeConfianca;
    }
}
