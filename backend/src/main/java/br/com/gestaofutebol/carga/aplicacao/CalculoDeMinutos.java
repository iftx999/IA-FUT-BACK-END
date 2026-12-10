package br.com.gestaofutebol.carga.aplicacao;

import br.com.gestaofutebol.carga.dominio.DadosDaPartida;
import br.com.gestaofutebol.carga.dominio.Minutagem;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Aplica a {@link Minutagem} aos dados gravados, com a duração padrão e o limite configurados. */
@Component
class CalculoDeMinutos {

    record Calculo(Minutagem minutagem, String inconsistencia) {}

    private final PropriedadesDaCarga propriedades;

    CalculoDeMinutos(PropriedadesDaCarga propriedades) {
        this.propriedades = propriedades;
    }

    int duracao(DadosDaPartida d) {
        return d.duracao() == null ? propriedades.duracaoPadraoMin() : d.duracao();
    }

    int maximoDeSubstituicoes() {
        return propriedades.maximoDeSubstituicoes();
    }

    Calculo calcular(DadosDaPartida d) {
        try {
            return new Calculo(
                    Minutagem.calcular(
                            d.titulares(),
                            d.reservas(),
                            duracao(d),
                            d.substituicoes(),
                            d.expulsoes(),
                            Math.max(
                                    propriedades.maximoDeSubstituicoes(),
                                    d.substituicoes().size())),
                    null);
        } catch (IllegalArgumentException e) {
            // A escalação mudou depois das substituições: conta só a escalação e avisa.
            return new Calculo(
                    Minutagem.calcular(d.titulares(), d.reservas(), duracao(d), List.of(), Map.of(), Integer.MAX_VALUE),
                    "As substituições não batem com a escalação atual: " + e.getMessage());
        }
    }
}
