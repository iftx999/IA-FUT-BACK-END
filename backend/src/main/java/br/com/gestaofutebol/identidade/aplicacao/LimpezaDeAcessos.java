package br.com.gestaofutebol.identidade.aplicacao;

import br.com.gestaofutebol.identidade.dominio.TentativasDeAcesso;
import br.com.gestaofutebol.identidade.dominio.TokensDeSenha;
import br.com.gestaofutebol.identidade.dominio.TokensRenovacao;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Apaga o que já não serve: sessões e links vencidos e tentativas fora de qualquer janela. */
@Component
public class LimpezaDeAcessos {

    private static final Logger LOG = LoggerFactory.getLogger(LimpezaDeAcessos.class);
    /** Folga depois do vencimento, para uma análise de incidente ainda achar o registro. */
    private static final Duration FOLGA = Duration.ofDays(7);

    private final TokensRenovacao sessoes;
    private final TokensDeSenha tokens;
    private final TentativasDeAcesso tentativas;
    private final PoliticaDeAcesso politica;
    private final Clock relogio;

    public LimpezaDeAcessos(
            TokensRenovacao sessoes,
            TokensDeSenha tokens,
            TentativasDeAcesso tentativas,
            PoliticaDeAcesso politica,
            Clock relogio) {
        this.sessoes = sessoes;
        this.tokens = tokens;
        this.tentativas = tentativas;
        this.politica = politica;
        this.relogio = relogio;
    }

    @Scheduled(
            fixedDelayString = "${gf.seguranca.acesso.limpeza}",
            initialDelayString = "${gf.seguranca.acesso.limpeza}")
    @Transactional
    public void executar() {
        Instant corte = relogio.instant().minus(FOLGA);
        Duration maiorJanela = politica.senha().janela();
        for (Duration janela : new Duration[] {
            politica.recuperacao().janela(),
            politica.convite().janela(),
            politica.codigo().janela()
        }) {
            maiorJanela = janela.compareTo(maiorJanela) > 0 ? janela : maiorJanela;
        }
        int total = sessoes.apagarVencidos(corte)
                + tokens.apagarVencidos(corte)
                + tentativas.apagarAntigas(relogio.instant().minus(maiorJanela));
        LOG.debug("Limpeza de acessos: {} registros", total);
    }
}
