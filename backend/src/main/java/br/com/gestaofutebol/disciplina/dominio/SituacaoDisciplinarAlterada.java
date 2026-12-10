package br.com.gestaofutebol.disciplina.dominio;

import br.com.gestaofutebol.compartilhado.aplicacao.EventoDeIntegracao;
import java.util.UUID;

/**
 * Um cartão mudou o estado disciplinar do atleta numa competição. Publicado na transação do
 * lançamento e entregue na fila como {@value #NOME} (o {@code CartaoRegistrado} da T018); os alertas
 * consomem (ADR 0010).
 */
public record SituacaoDisciplinarAlterada(
        UUID clubeId,
        UUID atletaId,
        UUID competicaoId,
        EstadoDisciplinar anterior,
        EstadoDisciplinar atual,
        int jogosDeSuspensao,
        UUID cartaoId)
        implements EventoDeIntegracao {

    public static final String NOME = "disciplina.situacao-alterada";

    @Override
    public String nomeDoEvento() {
        return NOME;
    }
}
