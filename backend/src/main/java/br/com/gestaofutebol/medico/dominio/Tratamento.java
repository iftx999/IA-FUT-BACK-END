package br.com.gestaofutebol.medico.dominio;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Tratamento de uma lesão. Dado de saúde, só para o perfil MEDICO.
 *
 * @param fim nulo enquanto o tratamento segue
 * @param responsavel profissional que conduz (nome livre: pode ser de fora do sistema)
 */
public record Tratamento(
        UUID id, UUID clubeId, UUID lesaoId, String protocolo, LocalDate inicio, LocalDate fim, String responsavel) {

    public static final int TAMANHO_MAXIMO_PROTOCOLO = 500;
    public static final int TAMANHO_MAXIMO_RESPONSAVEL = 120;

    public Tratamento {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(clubeId, "clubeId");
        Objects.requireNonNull(lesaoId, "lesaoId");
        Objects.requireNonNull(inicio, "inicio");
        protocolo = protocolo == null ? "" : protocolo.strip();
        responsavel = responsavel == null ? "" : responsavel.strip();
        if (protocolo.isEmpty() || protocolo.length() > TAMANHO_MAXIMO_PROTOCOLO) {
            throw new IllegalArgumentException("o protocolo é obrigatório e tem até 500 caracteres");
        }
        if (responsavel.isEmpty() || responsavel.length() > TAMANHO_MAXIMO_RESPONSAVEL) {
            throw new IllegalArgumentException("o responsável é obrigatório e tem até 120 caracteres");
        }
        if (fim != null && fim.isBefore(inicio)) {
            throw new IllegalArgumentException("o fim do tratamento não pode ser anterior ao início");
        }
    }

    /** Tratamento novo de uma lesão. Não começa antes da própria lesão. */
    public static Tratamento iniciar(
            Lesao lesao, String protocolo, LocalDate inicio, LocalDate fim, String responsavel) {
        exigirQueComecaDepoisDaLesao(lesao, inicio);
        return new Tratamento(UUID.randomUUID(), lesao.clubeId(), lesao.id(), protocolo, inicio, fim, responsavel);
    }

    public Tratamento comDados(
            Lesao lesao, String novoProtocolo, LocalDate novoInicio, LocalDate novoFim, String novoResponsavel) {
        exigirQueComecaDepoisDaLesao(lesao, novoInicio);
        return new Tratamento(id, clubeId, lesaoId, novoProtocolo, novoInicio, novoFim, novoResponsavel);
    }

    public boolean emAndamento() {
        return fim == null;
    }

    private static void exigirQueComecaDepoisDaLesao(Lesao lesao, LocalDate inicio) {
        if (inicio != null && inicio.isBefore(lesao.data())) {
            throw new IllegalArgumentException("o tratamento não pode começar antes da lesão");
        }
    }
}
