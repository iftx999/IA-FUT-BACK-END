package br.com.gestaofutebol.adversario.dominio;

import br.com.gestaofutebol.compartilhado.aplicacao.EventoDeIntegracao;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * A escalação provável do próximo adversário mudou (T029). Vira o alerta "Escalação" para a comissão
 * técnica. Só nomes e formação: nunca o motivo de alguém sair.
 *
 * @param versao cresce a cada mudança da mesma partida: é o que impede o alerta repetido
 * @param partida "Mandante x Visitante · dd/MM/yyyy HH:mm"
 * @param formacaoAntes nula se a formação não mudou
 * @param formacaoAgora nula se a formação não mudou
 */
public record EscalacaoProvavelAlterada(
        UUID eventoId,
        UUID clubeId,
        UUID partidaId,
        int versao,
        String adversario,
        String partida,
        List<String> entraram,
        List<String> sairam,
        String formacaoAntes,
        String formacaoAgora,
        Instant ocorridoEm)
        implements EventoDeIntegracao {

    public static final String NOME = "adversario.escalacao-provavel-alterada";

    public EscalacaoProvavelAlterada {
        Objects.requireNonNull(eventoId);
        Objects.requireNonNull(clubeId);
        Objects.requireNonNull(partidaId);
        entraram = List.copyOf(entraram);
        sairam = List.copyOf(sairam);
    }

    @Override
    public String nomeDoEvento() {
        return NOME;
    }
}
