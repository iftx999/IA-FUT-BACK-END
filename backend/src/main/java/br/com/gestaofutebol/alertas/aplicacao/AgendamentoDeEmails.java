package br.com.gestaofutebol.alertas.aplicacao;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Passa de tempos em tempos (gf.alertas.email.intervalo) mandando os e-mails vencidos: os que
 * esperavam o fim do horário silencioso e os que falharam antes.
 */
@Component
class AgendamentoDeEmails {

    private final JdbcTemplate jdbc;
    private final DespachoDeEmails despacho;
    private final Clock relogio;

    AgendamentoDeEmails(JdbcTemplate jdbc, DespachoDeEmails despacho, Clock relogio) {
        this.jdbc = jdbc;
        this.despacho = despacho;
        this.relogio = relogio;
    }

    @Scheduled(fixedDelayString = "${gf.alertas.email.intervalo}", initialDelayString = "${gf.alertas.email.intervalo}")
    void enviarVencidos() {
        List<UUID> clubes = jdbc.queryForList(
                "SELECT * FROM alertas_clubes_com_email_devido(?, ?)",
                UUID.class,
                Timestamp.from(Instant.now(relogio)),
                despacho.maximoTentativas());
        clubes.forEach(despacho::enviarDevidos);
    }
}
