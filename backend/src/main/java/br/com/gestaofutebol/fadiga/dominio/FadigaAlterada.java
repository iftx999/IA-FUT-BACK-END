package br.com.gestaofutebol.fadiga.dominio;

import br.com.gestaofutebol.compartilhado.aplicacao.EventoDeIntegracao;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * O nível de fadiga do atleta mudou desde a última avaliação do monitor. Entregue na fila como
 * {@value #NOME}; os alertas decidem se a mudança vira alerta (ADR 0010).
 *
 * @param mudancaId identifica esta mudança: reprocessar o evento nunca gera um segundo alerta
 * @param motivos os motivos do nível atual, como na tela (sem dado clínico)
 * @param referencia data avaliada
 */
public record FadigaAlterada(
        UUID clubeId,
        UUID atletaId,
        UUID mudancaId,
        NivelDeFadiga anterior,
        NivelDeFadiga atual,
        List<String> motivos,
        LocalDate referencia)
        implements EventoDeIntegracao {

    public static final String NOME = "fadiga.nivel-alterado";

    public FadigaAlterada {
        Objects.requireNonNull(clubeId);
        Objects.requireNonNull(atletaId);
        Objects.requireNonNull(mudancaId);
        Objects.requireNonNull(anterior);
        Objects.requireNonNull(atual);
        motivos = List.copyOf(motivos);
    }

    @Override
    public String nomeDoEvento() {
        return NOME;
    }
}
