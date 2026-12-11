package br.com.gestaofutebol.privacidade.dominio;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Pedido do atleta sobre os próprios dados (LGPD, art. 18). Concluído, não muda mais: é a prova de que o
 * clube respondeu.
 *
 * @param detalhe o que o atleta pediu; obrigatório na correção. Sem dado clínico
 * @param prazo último dia para responder
 */
public record PedidoDoTitular(
        UUID id,
        UUID clubeId,
        UUID atletaId,
        Tipo tipo,
        String detalhe,
        LocalDate recebidoEm,
        LocalDate prazo,
        UUID registradoPor,
        Situacao situacao,
        String resposta,
        UUID concluidoPor,
        Instant concluidoEm) {

    public static final int TAMANHO_MAXIMO_DO_TEXTO = 500;

    public enum Tipo {
        ACESSO,
        CORRECAO
    }

    public enum Situacao {
        ABERTO,
        ATENDIDO,
        RECUSADO
    }

    public PedidoDoTitular {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(clubeId, "clubeId");
        Objects.requireNonNull(atletaId, "atletaId");
        Objects.requireNonNull(tipo, "tipo");
        Objects.requireNonNull(recebidoEm, "recebidoEm");
        Objects.requireNonNull(prazo, "prazo");
        Objects.requireNonNull(registradoPor, "registradoPor");
        Objects.requireNonNull(situacao, "situacao");
    }

    public static PedidoDoTitular registrar(
            UUID clubeId,
            UUID atletaId,
            Tipo tipo,
            String detalhe,
            LocalDate recebidoEm,
            int diasDePrazo,
            LocalDate hoje,
            UUID autor) {
        if (recebidoEm.isAfter(hoje)) {
            throw new IllegalArgumentException("A data em que o pedido chegou não pode estar no futuro.");
        }
        String texto = limpar(detalhe);
        if (tipo == Tipo.CORRECAO && texto == null) {
            throw new IllegalArgumentException("Diga o que o atleta quer corrigir.");
        }
        return new PedidoDoTitular(
                UUID.randomUUID(),
                clubeId,
                atletaId,
                tipo,
                texto,
                recebidoEm,
                recebidoEm.plusDays(diasDePrazo),
                autor,
                Situacao.ABERTO,
                null,
                null,
                null);
    }

    public PedidoDoTitular concluir(Situacao nova, String textoDaResposta, UUID autor, Instant agora) {
        if (situacao != Situacao.ABERTO) {
            throw new IllegalStateException("pedido já concluído");
        }
        if (nova == Situacao.ABERTO) {
            throw new IllegalArgumentException("Escolha se o pedido foi atendido ou recusado.");
        }
        String texto = limpar(textoDaResposta);
        if (texto == null) {
            throw new IllegalArgumentException("Registre o que foi respondido ao atleta.");
        }
        return new PedidoDoTitular(
                id, clubeId, atletaId, tipo, detalhe, recebidoEm, prazo, registradoPor, nova, texto, autor, agora);
    }

    /** O último dia do prazo ainda vale. */
    public boolean vencido(LocalDate hoje) {
        return situacao == Situacao.ABERTO && hoje.isAfter(prazo);
    }

    private static String limpar(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String limpo = texto.strip();
        if (limpo.length() > TAMANHO_MAXIMO_DO_TEXTO) {
            throw new IllegalArgumentException("O texto passa de " + TAMANHO_MAXIMO_DO_TEXTO + " caracteres.");
        }
        return limpo;
    }
}
