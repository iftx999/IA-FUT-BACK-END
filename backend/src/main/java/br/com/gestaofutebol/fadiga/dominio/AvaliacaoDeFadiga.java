package br.com.gestaofutebol.fadiga.dominio;

import java.util.List;

/**
 * Resultado do motor para um atleta.
 *
 * @param motivos por que o atleta está no nível: regras disparadas (média ou alta), os indicadores
 *     abaixo dos limites (baixa) ou o que faltou para calcular (não calculado). Nunca vazio.
 * @param pendencias dados que faltam: com nível média ou alta, o nível pode estar subestimado
 */
public record AvaliacaoDeFadiga(NivelDeFadiga nivel, List<String> motivos, List<String> pendencias) {

    public AvaliacaoDeFadiga {
        motivos = List.copyOf(motivos);
        pendencias = List.copyOf(pendencias);
        if (motivos.isEmpty()) {
            throw new IllegalArgumentException("todo nível tem motivo");
        }
    }
}
