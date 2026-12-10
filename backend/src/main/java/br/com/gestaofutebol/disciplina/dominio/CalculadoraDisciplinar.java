package br.com.gestaofutebol.disciplina.dominio;

import br.com.gestaofutebol.calendario.dominio.RegulamentoDisciplinar;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Regras de cartão de um atleta numa competição. Regra pura: recebe o regulamento, os jogos do clube
 * na competição (em ordem de data) e os cartões do atleta nela. Documentada em
 * docs/08-regras-disciplinares.md.
 *
 * <ul>
 *   <li>Cada amarelo isolado na partida soma ao acúmulo. Ao chegar ao limite do regulamento, gera um
 *       jogo de suspensão e a contagem volta a zero.
 *   <li>Expulsão (vermelho direto ou dois amarelos na partida) gera os jogos de suspensão do
 *       regulamento. Os dois amarelos da expulsão não entram no acúmulo; um amarelo seguido de
 *       vermelho direto entra.
 *   <li>A suspensão é cumprida em cada jogo seguinte do clube na competição que for encerrado.
 *   <li>Se o regulamento define uma rodada para zerar, a contagem volta a zero no primeiro jogo a
 *       partir dela.
 *   <li>PENDURADO: sem suspensão pendente e a um amarelo do limite.
 * </ul>
 */
public final class CalculadoraDisciplinar {

    public SituacaoDisciplinar calcular(
            RegulamentoDisciplinar regulamento, List<JogoDoClube> jogosEmOrdem, List<Cartao> cartoesDoAtleta) {
        Objects.requireNonNull(regulamento, "regulamento");
        Map<UUID, List<Cartao>> porPartida = cartoesDoAtleta.stream().collect(Collectors.groupingBy(Cartao::partidaId));
        int acumulados = 0;
        int suspensao = 0;
        boolean zerou = false;

        for (JogoDoClube jogo : jogosEmOrdem) {
            if (suspensao > 0) {
                // Suspenso neste jogo: não joga, então não recebe cartão; cumpre se o jogo acabou.
                if (jogo.encerrado()) {
                    suspensao--;
                }
                continue;
            }
            Integer rodadaDeZerar = regulamento.zerarAmarelosNaRodada();
            if (!zerou && rodadaDeZerar != null && jogo.rodada() >= rodadaDeZerar) {
                acumulados = 0;
                zerou = true;
            }
            CartoesNaPartida cartoes = new CartoesNaPartida(porPartida.getOrDefault(jogo.partidaId(), List.of()));
            if (cartoes.expulso()) {
                suspensao += regulamento.jogosPorVermelho();
            }
            boolean amareloConta = cartoes.amarelos() == 1;
            if (amareloConta) {
                acumulados++;
                if (acumulados >= regulamento.amarelosParaSuspensao()) {
                    suspensao++;
                    acumulados = 0;
                }
            }
        }

        if (suspensao > 0) {
            return new SituacaoDisciplinar(acumulados, suspensao, EstadoDisciplinar.SUSPENSO);
        }
        boolean pendurado =
                regulamento.amarelosParaSuspensao() > 1 && acumulados == regulamento.amarelosParaSuspensao() - 1;
        return new SituacaoDisciplinar(
                acumulados, 0, pendurado ? EstadoDisciplinar.PENDURADO : EstadoDisciplinar.REGULAR);
    }
}
