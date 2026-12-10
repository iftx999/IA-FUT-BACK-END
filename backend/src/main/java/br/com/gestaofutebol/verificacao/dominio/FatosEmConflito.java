package br.com.gestaofutebol.verificacao.dominio;

import br.com.gestaofutebol.compartilhado.aplicacao.EventoDeIntegracao;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Fontes dizem coisas opostas sobre o mesmo assunto (T023). Vira o alerta "fontes em conflito" para o
 * analista. Publicado quando o assunto entra em conflito ou o conflito ganha fato novo. Não leva trecho
 * de texto nem detalhe clínico: só o dado em disputa e o que cada fonte diz.
 *
 * @param assunto chave estável do assunto (ex.: {@code disponibilidade:atleta:<id>})
 * @param dado o que está em disputa, para quem lê (ex.: "situação de Diego Rocha")
 * @param valores o que cada fonte diz (ex.: "Jornal A: indisponível")
 */
public record FatosEmConflito(
        UUID eventoId, UUID clubeId, String assunto, String dado, List<String> valores, Instant ocorridoEm)
        implements EventoDeIntegracao {

    public static final String NOME = "verificacao.fatos-em-conflito";

    public FatosEmConflito {
        Objects.requireNonNull(eventoId);
        Objects.requireNonNull(clubeId);
        Objects.requireNonNull(assunto);
        Objects.requireNonNull(dado);
        valores = List.copyOf(valores);
        if (valores.size() < 2) {
            throw new IllegalArgumentException("conflito precisa de ao menos dois valores");
        }
    }

    @Override
    public String nomeDoEvento() {
        return NOME;
    }
}
