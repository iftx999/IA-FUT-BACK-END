package br.com.gestaofutebol.adversario.dominio;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Métricas do adversário de uma partida, calculadas por código (T024). É a entrada do relatório
 * (T025): o LLM só interpreta estes números.
 *
 * @param formato versão da estrutura; muda quando um campo muda de sentido
 * @param referenciaEm data da partida: só entram jogos encerrados antes dela
 * @param forma últimos jogos, do mais recente
 * @param geral todos os jogos encerrados na competição
 * @param maisUtilizados nomes dos jogadores mais escalados
 * @param jogadores em ordem alfabética
 * @param bolaParada pênaltis, faltas e escanteios (T027); nas versões gravadas antes, tudo "sem dado"
 */
public record DossieDoAdversario(
        int formato,
        UUID partidaId,
        UUID competicaoId,
        UUID adversarioId,
        String adversarioNome,
        Instant referenciaEm,
        Metrica<List<JogoRecente>> forma,
        Metrica<Desempenho> geral,
        Metrica<Desempenho> comoMandante,
        Metrica<Desempenho> comoVisitante,
        Metrica<Formacoes> formacoes,
        Metrica<List<String>> maisUtilizados,
        List<JogadorDoAdversario> jogadores,
        BolaParada bolaParada) {

    public static final int FORMATO_ATUAL = 1;

    public DossieDoAdversario {
        jogadores = List.copyOf(jogadores);
        if (bolaParada == null) {
            bolaParada = BolaParada.anterior();
        }
    }
}
