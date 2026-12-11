package br.com.gestaofutebol.compartilhado.aplicacao;

import br.com.gestaofutebol.compartilhado.dominio.SecaoDeDados;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Parte de um módulo na cópia dos dados pessoais do atleta (T040). Todo módulo que guarda dado de atleta
 * implementa esta porta. Nunca entrega dado clínico: essa parte sai só pelo módulo {@code medico}, com
 * perfil MEDICO e auditoria.
 */
public interface DadosDoAtleta {

    /** Roda na transação da consulta, com o clube no contexto. */
    List<SecaoDeDados> doAtleta(UUID clubeId, UUID atletaId);

    /** Tabelas cobertas. O teste {@code CoberturaDosDadosDoAtletaIT} falha se alguma ficar sem dono. */
    Set<String> tabelas();
}
