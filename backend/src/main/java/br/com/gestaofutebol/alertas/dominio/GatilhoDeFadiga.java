package br.com.gestaofutebol.alertas.dominio;

import br.com.gestaofutebol.fadiga.dominio.NivelDeFadiga;
import java.util.Objects;

/**
 * Quando uma mudança de fadiga vira alerta: o atleta sobe e chega ao nível mínimo configurado
 * ({@code gf.alertas.fadiga.nivel-minimo}, alta por padrão). Descer ou ficar no mesmo nível não avisa;
 * por isso o mesmo episódio de fadiga alta avisa uma vez só.
 */
public record GatilhoDeFadiga(NivelDeFadiga minimo) {

    public GatilhoDeFadiga {
        Objects.requireNonNull(minimo);
        if (!minimo.resultadoDeRegra()) {
            throw new IllegalArgumentException("o nível mínimo do alerta de fadiga é MEDIA ou ALTA");
        }
    }

    public boolean dispara(NivelDeFadiga anterior, NivelDeFadiga atual) {
        return atual.compareTo(minimo) >= 0 && atual.compareTo(anterior) > 0;
    }
}
