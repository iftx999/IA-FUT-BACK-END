package br.com.gestaofutebol.elenco.aplicacao;

import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.CalculadoraDeStatus;
import br.com.gestaofutebol.elenco.dominio.CondicaoDisciplinar;
import br.com.gestaofutebol.elenco.dominio.CondicaoMedica;
import br.com.gestaofutebol.elenco.dominio.ConsultaDisciplinar;
import br.com.gestaofutebol.elenco.dominio.ConsultaMedica;
import br.com.gestaofutebol.elenco.dominio.SituacaoDoAtleta;
import br.com.gestaofutebol.elenco.dominio.StatusAtleta;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Único ponto da aplicação que entrega o status do atleta. Trabalha em lote: os fatos (cartões e
 * lesões) de todos os atletas vêm de uma vez, sem consulta por atleta (N+1).
 */
@Service
public class StatusDoAtletaServico {

    private final CalculadoraDeStatus calculadora = new CalculadoraDeStatus();
    private final ConsultaDisciplinar disciplina;
    private final ConsultaMedica medica;

    public StatusDoAtletaServico(ConsultaDisciplinar disciplina, ConsultaMedica medica) {
        this.disciplina = disciplina;
        this.medica = medica;
    }

    public Map<UUID, StatusAtleta> statusDe(Collection<Atleta> atletas) {
        Map<UUID, CondicaoDisciplinar> condicoes = new LinkedHashMap<>();
        Map<UUID, CondicaoMedica> medicas = new LinkedHashMap<>();
        atletas.stream()
                .collect(Collectors.groupingBy(Atleta::clubeId, Collectors.mapping(Atleta::id, Collectors.toList())))
                .forEach((clubeId, ids) -> {
                    condicoes.putAll(disciplina.condicoes(clubeId, ids));
                    medicas.putAll(medica.condicoes(clubeId, ids));
                });
        Map<UUID, StatusAtleta> resultado = new LinkedHashMap<>();
        for (Atleta atleta : atletas) {
            CondicaoDisciplinar condicao = condicoes.getOrDefault(atleta.id(), CondicaoDisciplinar.REGULAR);
            CondicaoMedica condicaoMedica = medicas.getOrDefault(atleta.id(), CondicaoMedica.DISPONIVEL);
            resultado.put(
                    atleta.id(), calculadora.calcular(new SituacaoDoAtleta(atleta.id(), condicao, condicaoMedica)));
        }
        return resultado;
    }

    public StatusAtleta statusDe(Atleta atleta) {
        return statusDe(List.of(atleta)).get(atleta.id());
    }
}
