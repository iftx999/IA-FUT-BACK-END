package br.com.gestaofutebol.elenco.dominio;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * Porta para a condição disciplinar dos atletas (implementada pelo módulo disciplina). Em lote, para
 * não consultar atleta por atleta. Atleta ausente do mapa está REGULAR.
 */
public interface ConsultaDisciplinar {

    Map<UUID, CondicaoDisciplinar> condicoes(UUID clubeId, Collection<UUID> atletaIds);
}
