package br.com.gestaofutebol.adversario.dominio;

import br.com.gestaofutebol.compartilhado.aplicacao.EventoDeIntegracao;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Uma etapa do relatório automático não andou (T026): falhou, ou não há próximo jogo cadastrado. Vira
 * alerta para o analista, um por ciclo e motivo. A mensagem é do sistema, nunca texto do LLM.
 *
 * @param cicloId a partida encerrada que abriu o ciclo
 * @param motivo chave curta do motivo ({@code SEM_PROXIMO_JOGO}, {@code FALHA_INICIAL}, {@code FALHA_48h})
 */
public record RelatorioAutomaticoPendente(
        UUID eventoId, UUID clubeId, UUID cicloId, String motivo, String titulo, String mensagem, Instant ocorridoEm)
        implements EventoDeIntegracao {

    public static final String NOME = "adversario.relatorio-pendente";

    public RelatorioAutomaticoPendente {
        Objects.requireNonNull(eventoId);
        Objects.requireNonNull(clubeId);
        Objects.requireNonNull(cicloId);
        Objects.requireNonNull(motivo);
        Objects.requireNonNull(titulo);
        Objects.requireNonNull(mensagem);
    }

    @Override
    public String nomeDoEvento() {
        return NOME;
    }
}
