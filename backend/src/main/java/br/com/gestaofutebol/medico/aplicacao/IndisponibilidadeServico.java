package br.com.gestaofutebol.medico.aplicacao;

import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Atletas;
import br.com.gestaofutebol.medico.dominio.IndisponibilidadeMedica;
import br.com.gestaofutebol.medico.dominio.Lesao;
import br.com.gestaofutebol.medico.dominio.Lesoes;
import br.com.gestaofutebol.medico.dominio.SituacaoLesao;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Quem está fora por lesão e quando volta, para todos os perfis: só situação e previsão de retorno,
 * nunca o tipo da lesão nem o tratamento. Não é detalhe clínico, por isso não gera auditoria.
 */
@Service
public class IndisponibilidadeServico {

    /** Lesionados primeiro, depois em retorno; dentro de cada grupo, quem volta antes (sem previsão no fim). */
    private static final Comparator<AtletaIndisponivel> ORDEM = Comparator.comparing(
                    (AtletaIndisponivel a) -> a.indisponibilidade().situacao() == SituacaoLesao.ATIVA ? 0 : 1)
            .thenComparing(
                    a -> a.indisponibilidade().previsaoRetorno(),
                    Comparator.nullsLast(Comparator.<LocalDate>naturalOrder()))
            .thenComparing(a -> a.atleta().nome());

    private final Lesoes lesoes;
    private final Atletas atletas;
    private final ContextoDeClube contexto;

    public IndisponibilidadeServico(Lesoes lesoes, Atletas atletas, ContextoDeClube contexto) {
        this.lesoes = lesoes;
        this.atletas = atletas;
        this.contexto = contexto;
    }

    @Transactional(readOnly = true)
    public Pagina<AtletaIndisponivel> listar(PedidoPagina pedido) {
        UUID clubeId = contexto.clubeAtual();
        Map<UUID, List<Lesao>> porAtleta =
                lesoes.abertas(clubeId).stream().collect(Collectors.groupingBy(Lesao::atletaId));
        Map<UUID, Atleta> atletasPorId = atletas.porIds(clubeId, porAtleta.keySet()).stream()
                .filter(Atleta::ativo)
                .collect(Collectors.toMap(Atleta::id, Function.identity()));
        List<AtletaIndisponivel> todos = porAtleta.entrySet().stream()
                .filter(e -> atletasPorId.containsKey(e.getKey()))
                .map(e -> IndisponibilidadeMedica.de(e.getKey(), e.getValue())
                        .map(i -> new AtletaIndisponivel(atletasPorId.get(e.getKey()), i)))
                .flatMap(Optional::stream)
                .sorted(ORDEM)
                .toList();
        return Pagina.de(todos, pedido);
    }
}
