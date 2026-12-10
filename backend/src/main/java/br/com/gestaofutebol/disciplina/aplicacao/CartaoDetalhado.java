package br.com.gestaofutebol.disciplina.aplicacao;

import br.com.gestaofutebol.calendario.aplicacao.PartidaDetalhada;
import br.com.gestaofutebol.disciplina.dominio.Cartao;
import br.com.gestaofutebol.elenco.dominio.Atleta;

/** Cartão com o atleta e a partida, como as telas mostram. */
public record CartaoDetalhado(Cartao cartao, Atleta atleta, PartidaDetalhada partida) {}
