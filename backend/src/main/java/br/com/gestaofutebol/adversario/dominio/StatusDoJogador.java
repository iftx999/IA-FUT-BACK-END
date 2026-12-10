package br.com.gestaofutebol.adversario.dominio;

import br.com.gestaofutebol.verificacao.dominio.SeloDoRelatorio;

/** Situação do jogador e o selo do fato que a sustenta (T023). */
public record StatusDoJogador(SituacaoDoJogador situacao, SeloDoRelatorio selo) {}
