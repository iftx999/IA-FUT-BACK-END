package br.com.gestaofutebol.ingestao.dominio;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Decide quais coletas estão devidas agora. Para cada partida vale só a janela vencida mais recente:
 * se o sistema ficou parado e perdeu a de 48 h, mas já passou a de 24 h, roda a de 24 h e a de 48 h é
 * pulada (o dado dela já estaria velho).
 *
 * <ul>
 *   <li>antes do início, só as janelas antes do jogo, e só de partida agendada;
 *   <li>depois do início, só as janelas depois do jogo (antecedência negativa, T015), e nunca de
 *       partida adiada.
 * </ul>
 */
public final class PlanoDeColetas {

    private PlanoDeColetas() {}

    public static List<JanelaDeColeta> devidas(
            FonteDados fonte, Collection<PartidaParaColeta> partidas, Instant agora) {
        if (!fonte.ativa()) {
            return List.of();
        }
        List<JanelaDeColeta> devidas = new ArrayList<>();
        for (PartidaParaColeta partida : partidas) {
            boolean comecou = !partida.dataHora().isAfter(agora);
            if (comecou ? partida.adiada() : !partida.agendada()) {
                continue;
            }
            JanelaDeColeta escolhida = null;
            // Antecedências vêm da maior para a menor: a última vencida é a mais recente.
            for (Duration antecedencia : fonte.antecedencias()) {
                if (antecedencia.isNegative() != comecou) {
                    continue;
                }
                var janela = new JanelaDeColeta(partida, antecedencia);
                if (!janela.momento().isAfter(agora)) {
                    escolhida = janela;
                }
            }
            if (escolhida != null) {
                devidas.add(escolhida);
            }
        }
        return devidas;
    }

    /**
     * Próxima coleta agendada da fonte: a janela futura mais cedo, antes de partida agendada ou depois de
     * partida que não foi adiada. Vazio se a fonte está desativada ou não há janela pela frente.
     */
    public static Optional<JanelaDeColeta> proxima(
            FonteDados fonte, Collection<PartidaParaColeta> partidas, Instant agora) {
        if (!fonte.ativa()) {
            return Optional.empty();
        }
        return partidas.stream()
                .flatMap(p -> fonte.antecedencias().stream()
                        .filter(a -> a.isNegative() ? !p.adiada() : p.agendada())
                        .map(a -> new JanelaDeColeta(p, a)))
                .filter(j -> j.momento().isAfter(agora))
                .min(Comparator.comparing(JanelaDeColeta::momento));
    }
}
