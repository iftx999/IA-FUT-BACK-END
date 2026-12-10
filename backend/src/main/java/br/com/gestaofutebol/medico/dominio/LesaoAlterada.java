package br.com.gestaofutebol.medico.dominio;

import br.com.gestaofutebol.compartilhado.aplicacao.EventoDeIntegracao;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Lesão registrada ou com situação alterada. Sem dado clínico: só atleta, situação e previsão de
 * retorno (ADR 0006). Entregue na fila como {@value #NOME}; os alertas consomem (ADR 0010).
 */
public record LesaoAlterada(
        UUID clubeId, UUID atletaId, UUID lesaoId, SituacaoLesao situacao, LocalDate previsaoRetorno, boolean nova)
        implements EventoDeIntegracao {

    public static final String NOME = "medico.lesao-alterada";

    @Override
    public String nomeDoEvento() {
        return NOME;
    }
}
