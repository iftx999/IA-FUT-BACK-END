package br.com.gestaofutebol.compartilhado.aplicacao;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Clube (tenant) da operação em curso. Em requisições web vem do token; em tarefas internas (seed,
 * agendamentos) é definido explicitamente com {@link #executarComo}.
 *
 * <p>O valor é aplicado no banco a cada transação ({@code app.clube_id}), e as políticas de RLS só
 * mostram linhas desse clube. Sem contexto, nenhuma linha de negócio é visível.
 */
public interface ContextoDeClube {

    Optional<UUID> clubeAtualOpcional();

    /** @throws SemContextoDeClubeException se não houver clube no contexto */
    default UUID clubeAtual() {
        return clubeAtualOpcional().orElseThrow(SemContextoDeClubeException::new);
    }

    /**
     * Executa a ação no contexto do clube informado. Transações abertas dentro da ação usam esse
     * clube; uma transação já aberta antes da chamada não é afetada.
     */
    <T> T executarComo(UUID clubeId, Supplier<T> acao);
}
