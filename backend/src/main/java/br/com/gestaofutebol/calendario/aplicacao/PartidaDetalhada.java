package br.com.gestaofutebol.calendario.aplicacao;

import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.Rodada;
import br.com.gestaofutebol.clube.dominio.Time;

/** Partida com os dados que a tela mostra junto (competição, rodada e times). */
public record PartidaDetalhada(Partida partida, Competicao competicao, Rodada rodada, Time mandante, Time visitante) {}
