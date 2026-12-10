package br.com.gestaofutebol.suporte;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Os alertas chegam pela fila, depois da resposta HTTP. Antes de conferir as notificações (inclusive
 * a ausência delas), o teste espera a caixa de saída do clube esvaziar e os alertas consumirem tudo.
 */
@TestComponent
public class FilaDeEventos {

    private static final Duration PRAZO = Duration.ofSeconds(20);

    private final Cenario cenario;
    private final JdbcTemplate jdbc;

    FilaDeEventos(Cenario cenario, JdbcTemplate jdbc) {
        this.cenario = cenario;
        this.jdbc = jdbc;
    }

    /** Espera todo evento do clube ser publicado e processado pelos alertas. */
    public void aguardarAlertas(UUID clubeId) {
        aguardar(() -> pendentes(clubeId) == 0, "eventos do clube " + clubeId + " processados pelos alertas");
    }

    /** Espera os alertas processarem o evento (pelo id do evento: messageId ou id no corpo). */
    public void aguardarProcessado(UUID clubeId, UUID eventoId) {
        aguardar(
                () -> Boolean.TRUE.equals(cenario.noClube(
                        clubeId,
                        () -> jdbc.queryForObject(
                                "SELECT EXISTS (SELECT 1 FROM evento_processado WHERE consumidor = 'alertas' AND"
                                        + " evento_id = ?)",
                                Boolean.class,
                                eventoId))),
                "evento " + eventoId + " processado pelos alertas");
    }

    private static void aguardar(java.util.function.BooleanSupplier condicao, String descricao) {
        Instant limite = Instant.now().plus(PRAZO);
        while (!condicao.getAsBoolean()) {
            if (Instant.now().isAfter(limite)) {
                throw new AssertionError("esperava: " + descricao);
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AssertionError(e);
            }
        }
    }

    private long pendentes(UUID clubeId) {
        Long n = cenario.noClube(
                clubeId,
                () -> jdbc.queryForObject(
                        "SELECT count(*) FROM evento_saida s WHERE s.clube_id = ? AND NOT EXISTS (SELECT 1 FROM"
                                + " evento_processado p WHERE p.consumidor = 'alertas' AND p.evento_id = s.id)",
                        Long.class,
                        clubeId));
        return n == null ? 0 : n;
    }
}
