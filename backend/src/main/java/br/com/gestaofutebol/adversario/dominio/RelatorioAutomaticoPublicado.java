package br.com.gestaofutebol.adversario.dominio;

import br.com.gestaofutebol.compartilhado.aplicacao.EventoDeIntegracao;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * O relatório automático do próximo adversário saiu (T026): o inicial, depois do jogo, ou uma revisão
 * antes do jogo. Vira o alerta "relatório pronto" ou "relatório atualizado" para a comissão técnica e o
 * gestor. Sem dado clínico: o resumo e as mudanças saem dos itens do relatório, que só têm status.
 *
 * @param partida "Mandante x Visitante · dd/MM/yyyy HH:mm"
 * @param mudancas o que mudou desde a versão anterior; vazio no inicial
 */
public record RelatorioAutomaticoPublicado(
        UUID eventoId,
        UUID clubeId,
        UUID relatorioId,
        UUID partidaId,
        int versao,
        boolean inicial,
        String adversario,
        String partida,
        String resumo,
        List<String> mudancas,
        Instant ocorridoEm)
        implements EventoDeIntegracao {

    public static final String NOME = "adversario.relatorio-publicado";

    public RelatorioAutomaticoPublicado {
        Objects.requireNonNull(eventoId);
        Objects.requireNonNull(clubeId);
        Objects.requireNonNull(relatorioId);
        Objects.requireNonNull(partidaId);
        mudancas = List.copyOf(mudancas);
    }

    @Override
    public String nomeDoEvento() {
        return NOME;
    }
}
