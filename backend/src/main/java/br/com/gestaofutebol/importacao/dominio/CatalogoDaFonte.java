package br.com.gestaofutebol.importacao.dominio;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Consultas feitas na hora a uma fonte (não pela coleta) para montar o clube a partir dela (T035): quais
 * equipes existem, em que campeonatos a equipe joga e os jogos dela. Ids são os da fonte.
 *
 * @throws br.com.gestaofutebol.compartilhado.aplicacao.ServicoExternoException se a fonte recusar ou
 *     não responder
 */
public interface CatalogoDaFonte {

    /** Código do conector que coleta desta fonte ({@code FonteDados.conector}). */
    String conector();

    List<EquipeNaFonte> buscarEquipes(String nome);

    List<CampeonatoNaFonte> campeonatos(String equipeId, int temporada);

    /** Jogos da equipe no campeonato, com a rodada como número (só de campeonato importável). */
    List<JogoNaFonte> jogosDaEquipe(String campeonatoId, int temporada, String equipeId);

    /** URL da fonte que o conector usa para coletar o campeonato na temporada. */
    String urlDaFonte(String campeonatoId, int temporada);

    /** Elenco atual da equipe na fonte (T036): nome, número e posição geral, sem data de nascimento. */
    List<AtletaNaFonte> elenco(String equipeId);

    /**
     * Datas de nascimento dos atletas que a fonte tem na equipe e temporada, por id do atleta na fonte.
     * Quando a fonte libera só parte (limite do plano, temporada fora do plano), devolve o que conseguiu
     * e explica em {@code aviso}; a falta da data nunca impede a lista.
     */
    Nascimentos nascimentos(String equipeId, int temporada);

    record EquipeNaFonte(String id, String nome, String pais) {}

    /**
     * @param importavel o formato padrão representa o campeonato (rodadas numeradas, pontos corridos)
     * @param motivo por que não é importável; nulo se é
     */
    record CampeonatoNaFonte(
            String id, String nome, String pais, LocalDate inicio, LocalDate fim, boolean importavel, String motivo) {}

    /**
     * @param numero número da camisa; nulo se a fonte não tem
     * @param posicao posição geral; nula se a fonte não tem ou usa outra
     */
    record AtletaNaFonte(String id, String nome, Integer numero, PosicaoGeral posicao) {}

    /** @param aviso por que faltam datas (nulo se a fonte respondeu tudo) */
    record Nascimentos(Map<String, LocalDate> porAtleta, String aviso) {
        public Nascimentos {
            porAtleta = Map.copyOf(porAtleta);
        }
    }

    record JogoNaFonte(String id, int rodada, Instant dataHora, EquipeNaFonte mandante, EquipeNaFonte visitante) {}
}
