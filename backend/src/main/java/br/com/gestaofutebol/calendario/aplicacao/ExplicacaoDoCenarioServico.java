package br.com.gestaofutebol.calendario.aplicacao;

import br.com.gestaofutebol.calendario.dominio.TextoDoCenario;
import br.com.gestaofutebol.calendario.dominio.ValidacaoDaExplicacao;
import br.com.gestaofutebol.compartilhado.aplicacao.ConflitoException;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.ia.dominio.ExplicacaoRedigida;
import br.com.gestaofutebol.ia.dominio.PedidoDeExplicacao;
import br.com.gestaofutebol.ia.dominio.RespostaDaIaRejeitadaException;
import br.com.gestaofutebol.ia.dominio.ServicoDeIa;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

/**
 * Explicação do cenário em linguagem simples (T033). O LLM só recebe as frases já calculadas. Fora de transação,
 * porque a chamada demora. A última explicação de cada cálculo fica em memória, para não pagar de novo pelo mesmo
 * texto.
 */
@Service
public class ExplicacaoDoCenarioServico {

    public record Explicacao(ExplicacaoRedigida redigida, List<TextoDoCenario.Item> itens) {}

    private record Chave(UUID clubeId, List<TextoDoCenario.Item> itens) {}

    private static final Logger LOG = LoggerFactory.getLogger(ExplicacaoDoCenarioServico.class);
    private static final int GUARDADAS = 200;

    private final CenarioServico cenarios;
    private final ServicoDeIa ia;
    private final ContextoDeClube contexto;
    private final Map<Chave, ExplicacaoRedigida> prontas =
            Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<Chave, ExplicacaoRedigida> maisAntiga) {
                    return size() > GUARDADAS;
                }
            });

    public ExplicacaoDoCenarioServico(CenarioServico cenarios, ServicoDeIa ia, ContextoDeClube contexto) {
        this.cenarios = cenarios;
        this.ia = ia;
        this.contexto = contexto;
    }

    @PreAuthorize("hasAnyRole('GESTOR', 'COMISSAO_TECNICA', 'ANALISTA')")
    public Explicacao explicar(UUID competicaoId, boolean calendarioConferido) {
        CenarioServico.Cenario cenario = cenarios.cenario(competicaoId, calendarioConferido);
        CenarioServico.Calculado calculado =
                cenario.calculado().orElseThrow(() -> new ConflitoException("Não há cenário calculado para explicar."));
        Chave chave = new Chave(contexto.clubeAtual(), calculado.itens());
        ExplicacaoRedigida pronta = prontas.get(chave);
        if (pronta == null) {
            pronta = ia.explicarCenario(new PedidoDeExplicacao(
                    calculado.time().nome(),
                    cenario.competicao(),
                    calculado.itens().stream()
                            .map(i -> new PedidoDeExplicacao.Item(i.id(), i.descricao()))
                            .toList()));
            List<String> motivos = ValidacaoDaExplicacao.motivos(pronta, calculado.itens());
            if (!motivos.isEmpty()) {
                LOG.warn("Explicação do cenário recusada: competicao={} motivos={}", competicaoId, motivos);
                throw new RespostaDaIaRejeitadaException("a explicação não bate com o cálculo");
            }
            prontas.put(chave, pronta);
        }
        return new Explicacao(pronta, calculado.itens());
    }
}
