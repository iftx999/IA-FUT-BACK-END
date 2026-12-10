package br.com.gestaofutebol.elenco.aplicacao;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.CalculadoraDeStatus;
import br.com.gestaofutebol.elenco.dominio.CondicaoDisciplinar;
import br.com.gestaofutebol.elenco.dominio.CondicaoMedica;
import br.com.gestaofutebol.elenco.dominio.ConsultaDisciplinar;
import br.com.gestaofutebol.elenco.dominio.ConsultaMedica;
import br.com.gestaofutebol.elenco.dominio.Posicao;
import br.com.gestaofutebol.elenco.dominio.SituacaoDoAtleta;
import br.com.gestaofutebol.elenco.dominio.StatusAtleta;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class StatusDoAtletaServicoTest {

    private static final UUID CLUBE = UUID.randomUUID();

    /** Fake da porta: devolve as condições cadastradas e conta as chamadas (uma por clube). */
    private static final class DisciplinaFalsa implements ConsultaDisciplinar {
        final Map<UUID, CondicaoDisciplinar> condicoes = new HashMap<>();
        final List<Collection<UUID>> chamadas = new ArrayList<>();

        @Override
        public Map<UUID, CondicaoDisciplinar> condicoes(UUID clubeId, Collection<UUID> atletaIds) {
            chamadas.add(atletaIds);
            Map<UUID, CondicaoDisciplinar> resultado = new HashMap<>(condicoes);
            resultado.keySet().retainAll(atletaIds);
            return resultado;
        }
    }

    private static final class MedicaFalsa implements ConsultaMedica {
        final Map<UUID, CondicaoMedica> condicoes = new HashMap<>();
        int chamadas;

        @Override
        public Map<UUID, CondicaoMedica> condicoes(UUID clubeId, Collection<UUID> atletaIds) {
            chamadas++;
            Map<UUID, CondicaoMedica> resultado = new HashMap<>(condicoes);
            resultado.keySet().retainAll(atletaIds);
            return resultado;
        }
    }

    private final DisciplinaFalsa disciplina = new DisciplinaFalsa();
    private final MedicaFalsa medica = new MedicaFalsa();
    private final StatusDoAtletaServico servico = new StatusDoAtletaServico(disciplina, medica);

    private static Atleta atleta(String nome) {
        return Atleta.novo(CLUBE, nome, Posicao.MEIO_CAMPO, LocalDate.of(2000, 1, 1), LocalDate.of(2026, 1, 1));
    }

    /** Precedência: LESIONADO, SUSPENSO, EM_RETORNO, PENDURADO, APTO (ADR 0006). */
    @ParameterizedTest(name = "{0} + {1} -> {2}")
    @CsvSource({
        "REGULAR, DISPONIVEL, APTO",
        "PENDURADO, DISPONIVEL, PENDURADO",
        "SUSPENSO, DISPONIVEL, SUSPENSO",
        "REGULAR, EM_RETORNO, EM_RETORNO",
        "PENDURADO, EM_RETORNO, EM_RETORNO",
        "SUSPENSO, EM_RETORNO, SUSPENSO",
        "REGULAR, LESIONADO, LESIONADO",
        "PENDURADO, LESIONADO, LESIONADO",
        "SUSPENSO, LESIONADO, LESIONADO",
    })
    void precedencia(CondicaoDisciplinar disciplinar, CondicaoMedica condicaoMedica, StatusAtleta esperado) {
        CalculadoraDeStatus calculadora = new CalculadoraDeStatus();
        assertThat(calculadora.calcular(new SituacaoDoAtleta(UUID.randomUUID(), disciplinar, condicaoMedica)))
                .isEqualTo(esperado);
    }

    @Test
    void calculaEmLoteNumaUnicaConsultaPorClubeEMantemAOrdem() {
        List<Atleta> elenco = List.of(atleta("A"), atleta("B"), atleta("C"));
        disciplina.condicoes.put(elenco.get(1).id(), CondicaoDisciplinar.SUSPENSO);
        disciplina.condicoes.put(elenco.get(2).id(), CondicaoDisciplinar.PENDURADO);
        medica.condicoes.put(elenco.get(0).id(), CondicaoMedica.LESIONADO);

        var status = servico.statusDe(elenco);

        assertThat(status.keySet())
                .containsExactlyElementsOf(elenco.stream().map(Atleta::id).toList());
        assertThat(status.values())
                .containsExactly(StatusAtleta.LESIONADO, StatusAtleta.SUSPENSO, StatusAtleta.PENDURADO);
        assertThat(disciplina.chamadas).hasSize(1);
        assertThat(medica.chamadas).isEqualTo(1);
    }

    @Test
    void atletaInativoTambemTemStatus() {
        Atleta inativo = atleta("D").inativado();
        assertThat(servico.statusDe(inativo)).isEqualTo(StatusAtleta.APTO);
    }
}
