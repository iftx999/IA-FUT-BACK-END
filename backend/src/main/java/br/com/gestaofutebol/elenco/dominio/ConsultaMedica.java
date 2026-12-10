package br.com.gestaofutebol.elenco.dominio;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * Porta para a condição médica dos atletas (implementada pelo módulo medico). Em lote, para não
 * consultar atleta por atleta. Atleta ausente do mapa está DISPONIVEL.
 */
public interface ConsultaMedica {

    Map<UUID, CondicaoMedica> condicoes(UUID clubeId, Collection<UUID> atletaIds);
}
