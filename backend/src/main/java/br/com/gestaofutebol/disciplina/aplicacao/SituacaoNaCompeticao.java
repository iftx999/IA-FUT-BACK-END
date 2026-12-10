package br.com.gestaofutebol.disciplina.aplicacao;

import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.disciplina.dominio.SituacaoDisciplinar;
import br.com.gestaofutebol.elenco.dominio.Atleta;

/** Situação disciplinar de um atleta numa competição, com o total de cartões nela. */
public record SituacaoNaCompeticao(
        Atleta atleta, Competicao competicao, SituacaoDisciplinar situacao, int amarelos, int vermelhos) {}
