package br.com.gestaofutebol.medico.aplicacao;

import br.com.gestaofutebol.elenco.dominio.CondicaoMedica;
import br.com.gestaofutebol.elenco.dominio.ConsultaMedica;
import br.com.gestaofutebol.medico.dominio.IndisponibilidadeMedica;
import br.com.gestaofutebol.medico.dominio.Lesao;
import br.com.gestaofutebol.medico.dominio.Lesoes;
import br.com.gestaofutebol.medico.dominio.SituacaoLesao;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implementa a porta do elenco: devolve só a condição (LESIONADO ou EM_RETORNO), nunca o tipo da lesão.
 * Sem restrição de perfil, porque o status do atleta é visível a todos.
 */
@Service
public class CondicaoMedicaServico implements ConsultaMedica {

    private final Lesoes lesoes;

    public CondicaoMedicaServico(Lesoes lesoes) {
        this.lesoes = lesoes;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, CondicaoMedica> condicoes(UUID clubeId, Collection<UUID> atletaIds) {
        Map<UUID, List<Lesao>> porAtleta =
                lesoes.abertasDos(clubeId, atletaIds).stream().collect(Collectors.groupingBy(Lesao::atletaId));
        Map<UUID, CondicaoMedica> resultado = new HashMap<>();
        porAtleta.forEach((atletaId, abertas) -> IndisponibilidadeMedica.de(atletaId, abertas)
                .ifPresent(i -> resultado.put(
                        atletaId,
                        i.situacao() == SituacaoLesao.ATIVA ? CondicaoMedica.LESIONADO : CondicaoMedica.EM_RETORNO)));
        return resultado;
    }
}
