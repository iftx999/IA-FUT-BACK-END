package br.com.gestaofutebol.calendario.dominio;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Confere se o calendário gravado parece completo (T033). Faltando jogos, "garantido" e "impossível" seriam
 * afirmações falsas. Completo é turno único ou turno e returno: todos jogam o mesmo número de vezes, uma ou duas
 * contra cada um.
 */
public record CalendarioDaTabela(int times, int jogosCadastrados, boolean completo) {

    public static CalendarioDaTabela de(Collection<Partida> partidas) {
        Map<UUID, Integer> jogosPorTime = new HashMap<>();
        for (Partida p : partidas) {
            jogosPorTime.merge(p.mandanteId(), 1, Integer::sum);
            jogosPorTime.merge(p.visitanteId(), 1, Integer::sum);
        }
        int times = jogosPorTime.size();
        boolean completo = times > 1
                && (jogosPorTime.values().stream().allMatch(n -> n == times - 1)
                        || jogosPorTime.values().stream().allMatch(n -> n == 2 * (times - 1)));
        return new CalendarioDaTabela(times, partidas.size(), completo);
    }
}
