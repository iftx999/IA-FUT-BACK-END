package br.com.gestaofutebol.importacao.aplicacao;

import br.com.gestaofutebol.importacao.dominio.Equivalencia;
import br.com.gestaofutebol.importacao.dominio.Equivalencias;
import br.com.gestaofutebol.importacao.dominio.Reconciliador;
import br.com.gestaofutebol.importacao.dominio.TipoDeEntidade;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

/**
 * Reconciliação com memória: a equivalência gravada vale antes de qualquer comparação de nome (o que
 * o analista ligou ou ignorou fica decidido). Pendente é tentada de novo a cada importação, porque o
 * atleta ou o time podem ter sido cadastrados depois.
 */
@Component
class Reconciliacao {

    private final Equivalencias equivalencias;
    private final Reconciliador reconciliador;

    Reconciliacao(Equivalencias equivalencias, PropriedadesDaImportacao propriedades) {
        this.equivalencias = equivalencias;
        this.reconciliador = new Reconciliador(propriedades.similaridadeMinima());
    }

    Optional<UUID> ligar(
            UUID clubeId,
            UUID fonteId,
            TipoDeEntidade tipo,
            String idExterno,
            String nome,
            Supplier<List<Reconciliador.Candidato>> candidatos,
            Instant agora) {
        Optional<Equivalencia> gravada = equivalencias.porChave(clubeId, fonteId, tipo, idExterno);
        if (gravada.isPresent()) {
            switch (gravada.get().situacao()) {
                case LIGADA -> {
                    return Optional.of(gravada.get().entidadeId());
                }
                case IGNORADA -> {
                    return Optional.empty();
                }
                case PENDENTE -> {}
            }
        }
        Reconciliador.Resultado resultado = reconciliador.reconciliar(nome, tipo, candidatos.get());
        if (resultado.ligado().isPresent()) {
            Equivalencia ligada = Equivalencia.ligadaAutomaticamente(
                    clubeId, fonteId, tipo, idExterno, nome, resultado.ligado().get(), agora);
            equivalencias.salvar(gravada.map(g -> new Equivalencia(
                            g.id(),
                            g.clubeId(),
                            g.fonteId(),
                            g.tipo(),
                            g.idExterno(),
                            nome,
                            ligada.entidadeId(),
                            ligada.situacao(),
                            List.of(),
                            true,
                            g.criadaEm(),
                            agora,
                            null))
                    .orElse(ligada));
            return resultado.ligado();
        }
        equivalencias.salvar(gravada.map(g -> g.comSugestoes(nome, resultado.sugestoes()))
                .orElseGet(() ->
                        Equivalencia.pendente(clubeId, fonteId, tipo, idExterno, nome, resultado.sugestoes(), agora)));
        return Optional.empty();
    }

    /** Partida e cartão: criados pela importação, ligados na hora. */
    Optional<UUID> jaImportado(UUID clubeId, UUID fonteId, TipoDeEntidade tipo, String idExterno) {
        return equivalencias
                .porChave(clubeId, fonteId, tipo, idExterno)
                .filter(Equivalencia::ligada)
                .map(Equivalencia::entidadeId);
    }

    void registrarImportado(
            UUID clubeId,
            UUID fonteId,
            TipoDeEntidade tipo,
            String idExterno,
            String nome,
            UUID entidade,
            Instant agora) {
        equivalencias.salvar(
                Equivalencia.ligadaAutomaticamente(clubeId, fonteId, tipo, idExterno, nome, entidade, agora));
    }
}
